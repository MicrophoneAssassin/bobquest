package dev.bobquest.client;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.bobquest.Bobquest;
import dev.bobquest.network.PartyStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.util.TriState;

/**
 * Party members' names, in their role's color, through walls, while sneaking and at any distance
 * the server still sends them. Drawn after the level instead of with the player, because the game
 * skips players that are over about 64 blocks away or in unloaded sections. Replaces the vanilla
 * name, which stays as it is for everyone else.
 */
@EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT)
public final class PartyNameplates {
    private static final float SCALE = 0.025F;
    /** Past this many blocks names grow with distance, so they keep the same size on screen. */
    private static final double FULL_SIZE_DISTANCE = 8;
    /** Bottom of the name above the player's name tag point, as in vanilla. */
    private static final double HEIGHT = 0.275;
    private static final int NO_ROLE = 0xFFFFFFFF;
    /** The barely visible white vanilla uses to draw a name's background. */
    private static final int FAINT = 0x20FFFFFF;

    private PartyNameplates() {
    }

    /** This player's party entry if their party name should be drawn, otherwise null. */
    private static PartyStatePayload.Member shown(Player player) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!Minecraft.renderNames() || minecraft.player == null || player == minecraft.player
                || player == minecraft.getCameraEntity() || player.isSpectator() && !minecraft.player.isSpectator()) {
            return null;
        }
        return PartyStatePayload.latest.member(player.getUUID());
    }

    @SubscribeEvent
    static void onNameTag(RenderNameTagEvent event) {
        if (event.getEntity() instanceof Player player && shown(player) != null) {
            event.setCanRender(TriState.FALSE);
        }
    }

    @SubscribeEvent
    static void onRenderLevel(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || minecraft.level == null
                || !PartyStatePayload.latest.inParty()) {
            return;
        }
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        for (AbstractClientPlayer player : minecraft.level.players()) {
            PartyStatePayload.Member member = shown(player);
            if (member != null) {
                draw(event, player, member.role() == null ? NO_ROLE : member.role().color(), buffers);
            }
        }
    }

    private static void draw(RenderLevelStageEvent event, AbstractClientPlayer player, int color, MultiBufferSource.BufferSource buffers) {
        Minecraft minecraft = Minecraft.getInstance();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(!player.level().tickRateManager().isEntityFrozen(player));
        Vec3 tag = player.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, player.getViewYRot(partialTick));
        if (tag == null) {
            return;
        }
        Vec3 pos = player.getPosition(partialTick).add(tag).add(0, HEIGHT, 0).subtract(event.getCamera().getPosition());
        // A nickname keeps its own gold; the role color only fills in where the name has none.
        drawText(player.getDisplayName(), -minecraft.font.lineHeight, color, facingCamera(event, pos), buffers);
    }

    /** A pose for text at a point relative to the camera, facing it, that stays readable far away. */
    static PoseStack facingCamera(RenderLevelStageEvent event, Vec3 pos) {
        float scale = SCALE * (float) Math.max(1, pos.length() / FULL_SIZE_DISTANCE);

        PoseStack pose = new PoseStack();
        pose.mulPose(event.getModelViewMatrix());
        pose.translate(pos.x, pos.y, pos.z);
        pose.mulPose(event.getCamera().rotation());
        pose.scale(scale, -scale, scale);
        return pose;
    }

    /** One centered line of text on a dark background, through walls. */
    static void drawText(Component text, float y, int color, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        float x = -font.width(text) / 2F;
        int background = (int) (minecraft.options.getBackgroundOpacity(0.25F) * 255) << 24;
        // The background covers its own text, so the readable text goes on top in a second pass. Each pass
        // is sent off by itself, because see-through text is sorted by distance within a batch.
        font.drawInBatch(text, x, y, FAINT, false, pose.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, background, LightTexture.FULL_BRIGHT);
        buffers.endBatch();
        font.drawInBatch(text, x, y, color, false, pose.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
        buffers.endBatch();
    }
}
