package dev.bobquest.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.bobquest.Bobquest;
import dev.bobquest.network.PartyStatePayload;
import dev.bobquest.network.PingActionPayload;
import dev.bobquest.network.PingPayload;
import dev.bobquest.party.Pings;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Pings on the client: finds what the player is looking at when they press the ping key, and draws
 * party members' pings in the world, through walls and the same size at any distance.
 * {@link PartyCompassOverlay} shows them too.
 */
@EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT)
public final class PingMarkers {
    private static final int HOSTILE = 0xFFFF5555;
    private static final int NO_ROLE = 0xFFFFFFFF;
    private static final int LINE = 10;
    /** Farther pings are drawn this many blocks away in the same direction, so they're never past what the game draws. */
    private static final double MAX_DRAW_DISTANCE = 64;

    /** A ping to draw right now. */
    record Spot(PingPayload ping, PartyStatePayload.Member owner, Vec3 pos, boolean onEntity) {
        /** The pinger's role color, or red for a hostile mob. */
        int color() {
            return ping.hostile() ? HOSTILE : ownerColor();
        }

        int ownerColor() {
            return owner.role() == null ? NO_ROLE : owner.role().color();
        }
    }

    private PingMarkers() {
    }

    /** Pings what the player is looking at. */
    static void pingTarget() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1).scale(Pings.RANGE));
        // Visual shapes let the ping through glass and plants, which would otherwise be in the way far off.
        BlockHitResult far = player.level().clip(new ClipContext(eye, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, far.getLocation(),
                new AABB(eye, far.getLocation()).inflate(1), entity -> canPing(player, entity));
        if (entityHit != null) {
            Entity entity = entityHit.getEntity() instanceof PartEntity<?> part ? part.getParent() : entityHit.getEntity();
            PacketDistributor.sendToServer(new PingActionPayload(entity.getId(), BlockPos.ZERO, Vec3.ZERO));
            return;
        }
        // Within reach, whatever block is outlined: that's how to ping a flower or a crop.
        BlockHitResult hit = minecraft.hitResult instanceof BlockHitResult near && near.getType() == HitResult.Type.BLOCK
                && !seeThrough(player, near.getBlockPos()) ? near : far;
        if (hit.getType() == HitResult.Type.MISS) {
            player.displayClientMessage(Component.translatable("bobquest.ping.nothing").withStyle(ChatFormatting.RED), true);
            return;
        }
        PacketDistributor.sendToServer(new PingActionPayload(PingActionPayload.NO_ENTITY, hit.getBlockPos(), hit.getLocation()));
    }

    private static boolean canPing(LocalPlayer player, Entity entity) {
        return entity.isAlive() && !entity.isSpectator() && !entity.isInvisibleTo(player)
                && entity.getRootVehicle() != player.getRootVehicle() && (entity.isPickable() || entity instanceof ItemEntity);
    }

    /** Whether a block is solid but looked through, like glass. */
    private static boolean seeThrough(LocalPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        return !state.getCollisionShape(player.level(), pos).isEmpty()
                && state.getVisualShape(player.level(), pos, net.minecraft.world.phys.shapes.CollisionContext.of(player)).isEmpty();
    }

    /** The pings to draw in this dimension. Forgets those that ran out, or whose target this client saw disappear. */
    static List<Spot> spots(float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        List<Spot> out = new ArrayList<>();
        Iterator<PingPayload.Shown> all = PingPayload.SHOWN.values().iterator();
        while (all.hasNext()) {
            PingPayload.Shown shown = all.next();
            PingPayload ping = shown.ping;
            PartyStatePayload.Member owner = PartyStatePayload.latest.member(ping.owner());
            if (shown.expired() || owner == null) {
                all.remove();
                continue;
            }
            if (ping.dimension() != minecraft.level.dimension()) {
                continue;
            }
            boolean onEntity = ping.entity() != PingActionPayload.NO_ENTITY;
            Entity entity = onEntity ? minecraft.level.getEntity(ping.entity()) : null;
            if (entity != null && entity.isAlive()) {
                shown.seen = true;
                out.add(new Spot(ping, owner, entity.getPosition(partialTick).add(0, entity.getBbHeight(), 0), true));
            } else if (entity != null || shown.seen) {
                all.remove();
            } else {
                out.add(new Spot(ping, owner, ping.pos(), onEntity));
            }
        }
        return out;
    }

    @SubscribeEvent
    static void onRenderLevel(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || minecraft.level == null || minecraft.player == null
                || minecraft.options.hideGui || PingPayload.SHOWN.isEmpty()) {
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        for (Spot spot : spots(partialTick)) {
            draw(event, spot, minecraft.player.getPosition(partialTick).distanceTo(spot.pos()), buffers);
        }
    }

    private static void draw(RenderLevelStageEvent event, Spot spot, double distance, MultiBufferSource.BufferSource buffers) {
        Vec3 pos = spot.pos().subtract(event.getCamera().getPosition());
        if (pos.length() > MAX_DRAW_DISTANCE) {
            pos = pos.normalize().scale(MAX_DRAW_DISTANCE);
        }
        PoseStack pose = PartyNameplates.facingCamera(event, pos);
        // Entities get a gap below the diamond, where their name may be.
        float y = spot.onEntity() ? -3 * LINE : -LINE;
        PartyNameplates.drawText(Component.literal("◆"), y, spot.color(), pose, buffers);
        PartyNameplates.drawText(Component.translatable("bobquest.ping.owner", spot.owner().name(), Math.round(distance)),
                y - LINE, spot.ownerColor(), pose, buffers);
        PartyNameplates.drawText(spot.ping().label(), y - 2 * LINE, spot.ping().hostile() ? HOSTILE : NO_ROLE, pose, buffers);
    }
}
