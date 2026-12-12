package dev.bobquest.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.ClientConfig;
import dev.bobquest.network.PartyPositionsPayload;
import dev.bobquest.network.PartyStatePayload;
import dev.bobquest.party.PartyCompass;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * The party compass: a strip at the top of the screen with the four directions and each party
 * member's head where they are, framed in their role's color. Members outside the strip wait at the
 * end you should turn towards. The name and distance of the member you face is written below it.
 * Only shown while another member is online; boss bars move down to make room.
 */
public final class PartyCompassOverlay {
    private static final int TOP = 3;
    private static final int HEIGHT = 12;
    private static final int MAX_WIDTH = 200;
    /** Degrees from the middle of the strip to either end. */
    private static final float HALF_ARC = 90;
    /** Facing within this many degrees of a member shows their name. */
    private static final float NAME_ARC = 15;
    /** Members this many blocks higher or lower get an up or down arrow. */
    private static final int LEVEL_DIFFERENCE = 8;
    private static final int HEAD = 8;
    /** How far boss bars move down: the strip and the line of text below it. */
    private static final int BOSS_BAR_SHIFT = TOP + HEIGHT + 10;
    private static final int NO_ROLE = 0xFFFFFFFF;
    private static final String[] DIRECTIONS = {"s", "w", "n", "e"};

    private record Marker(PartyStatePayload.Member member, float turn, double distance, double up) {
    }

    private PartyCompassOverlay() {
    }

    private static boolean visible() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.options.hideGui
                || minecraft.getDebugOverlay().showDebugScreen() || minecraft.options.keyPlayerList.isDown()
                || !ClientConfig.PARTY_COMPASS.get()) {
            return false;
        }
        return PartyPositionsPayload.latest.spots().stream().anyMatch(spot -> member(spot) != null);
    }

    /** The party entry for a position, or null if it's out of date: they left or went offline. */
    private static PartyStatePayload.Member member(PartyPositionsPayload.Spot spot) {
        PartyStatePayload.Member member = PartyStatePayload.latest.member(spot.id());
        return member != null && member.online() ? member : null;
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        if (!visible()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer me = minecraft.player;
        float partialTick = delta.getGameTimeDeltaPartialTick(false);
        float yaw = me.getViewYRot(partialTick);
        Vec3 here = me.getPosition(partialTick);

        List<Marker> markers = new ArrayList<>();
        List<Component> elsewhere = new ArrayList<>();
        for (PartyPositionsPayload.Spot spot : PartyPositionsPayload.latest.spots()) {
            PartyStatePayload.Member member = member(spot);
            if (member == null) {
                continue;
            }
            GlobalPos pos = spot.pos();
            if (pos.dimension() != me.level().dimension()) {
                elsewhere.add(Component.translatable("bobquest.compass.elsewhere", member.name(),
                        JournalScreen.dimensionName(pos.dimension().location())));
                continue;
            }
            // Players close enough to be on this client move smoothly instead of twice a second.
            Player seen = minecraft.level.getPlayerByUUID(spot.id());
            Vec3 there = seen != null ? seen.getPosition(partialTick) : Vec3.atBottomCenterOf(pos.pos());
            Vec3 way = there.subtract(here);
            markers.add(new Marker(member, PartyCompass.turn(yaw, PartyCompass.bearing(way.x, way.z)), way.length(), way.y));
        }

        Font font = minecraft.font;
        int width = Math.min(MAX_WIDTH, graphics.guiWidth() - 40);
        int center = graphics.guiWidth() / 2;
        int left = center - width / 2;
        graphics.fill(left, TOP, left + width, TOP + HEIGHT, 0x80000000);
        graphics.fill(center, TOP, center + 1, TOP + HEIGHT, 0x60FFFFFF);
        for (int i = 0; i < 8; i++) {
            float turn = PartyCompass.turn(yaw, i * 45);
            if (Math.abs(turn) > HALF_ARC - 5) {
                continue;
            }
            int x = x(center, width, turn);
            if (i % 2 == 0) {
                Component letter = Component.translatable("bobquest.compass." + DIRECTIONS[i / 2]);
                graphics.drawString(font, letter, x - font.width(letter) / 2, TOP + 2, 0xFFC0C0C0);
            } else {
                graphics.fill(x, TOP + 4, x + 1, TOP + HEIGHT - 4, 0xFF808080);
            }
        }

        // The member you're facing is drawn last, on top of the others.
        markers.sort(Comparator.comparingDouble(m -> -Math.abs(m.turn())));
        for (Marker marker : markers) {
            draw(graphics, marker, x(center, width, Mth.clamp(marker.turn(), -HALF_ARC, HALF_ARC)));
        }

        Marker facing = markers.isEmpty() ? null : markers.get(markers.size() - 1);
        if (facing != null && Math.abs(facing.turn()) <= NAME_ARC) {
            String arrow = facing.up() > LEVEL_DIFFERENCE ? " ▲" : facing.up() < -LEVEL_DIFFERENCE ? " ▼" : "";
            Component text = Component.translatable("bobquest.compass.member", facing.member().name(), Math.round(facing.distance())).append(arrow);
            graphics.drawCenteredString(font, text, center, TOP + HEIGHT + 3, color(facing.member()));
        } else if (!elsewhere.isEmpty()) {
            // Several members in other dimensions take turns.
            Component text = elsewhere.get((int) (me.level().getGameTime() / 60 % elsewhere.size()));
            graphics.drawCenteredString(font, text, center, TOP + HEIGHT + 3, SkillsScreen.GRAY);
        }
    }

    private static void draw(GuiGraphics graphics, Marker marker, int x) {
        int color = color(marker.member());
        int left = x - HEAD / 2;
        int top = TOP + (HEIGHT - HEAD) / 2;
        graphics.fill(left - 1, top - 1, left + HEAD + 1, top + HEAD + 1, color);
        PlayerInfo info = Minecraft.getInstance().getConnection().getPlayerInfo(marker.member().id());
        if (info != null) {
            PlayerFaceRenderer.draw(graphics, info.getSkin(), left, top, HEAD);
        }
        if (Math.abs(marker.turn()) > HALF_ARC) {
            boolean right = marker.turn() > 0;
            graphics.drawString(Minecraft.getInstance().font, right ? "▶" : "◀", right ? left + HEAD + 3 : left - 9, TOP + 2, color);
        }
    }

    private static int x(int center, int width, float turn) {
        return center + Math.round(turn / HALF_ARC * (width / 2F));
    }

    private static int color(PartyStatePayload.Member member) {
        return member.role() == null ? NO_ROLE : member.role().color();
    }

    @EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Registration {
        @SubscribeEvent
        static void onRegister(RegisterGuiLayersEvent event) {
            event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, Bobquest.id("party_compass"), PartyCompassOverlay::render);
        }
    }

    /** Moves boss bars below the compass. */
    @EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT)
    static final class BossBars {
        private static boolean moved;

        // Last, and not when cancelled: then there's no Post event to move things back.
        @SubscribeEvent(priority = EventPriority.LOWEST)
        static void before(RenderGuiLayerEvent.Pre event) {
            if (event.getName().equals(VanillaGuiLayers.BOSS_OVERLAY) && visible()) {
                event.getGuiGraphics().pose().pushPose();
                event.getGuiGraphics().pose().translate(0, BOSS_BAR_SHIFT, 0);
                moved = true;
            }
        }

        @SubscribeEvent(priority = EventPriority.HIGHEST)
        static void after(RenderGuiLayerEvent.Post event) {
            if (moved && event.getName().equals(VanillaGuiLayers.BOSS_OVERLAY)) {
                event.getGuiGraphics().pose().popPose();
                moved = false;
            }
        }
    }
}
