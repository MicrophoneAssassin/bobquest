package dev.bobquest.client;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

import dev.bobquest.Bobquest;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/** The keys that open the skills screen (K), the party screen (O) and the journal (J), and the one that pings (Z); all can be changed in Controls. */
public final class SkillKeys {
    public static final KeyMapping OPEN_SKILLS = new KeyMapping("key.bobquest.skills", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.bobquest");
    public static final KeyMapping OPEN_PARTY = new KeyMapping("key.bobquest.party", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, "key.categories.bobquest");
    // J is also JourneyMap's map key by default; JourneyMapDefaults moves that one to M.
    public static final KeyMapping OPEN_JOURNAL = new KeyMapping("key.bobquest.journal", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.bobquest");
    public static final KeyMapping PING = new KeyMapping("key.bobquest.ping", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.bobquest");

    private SkillKeys() {
    }

    @EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Registration {
        @SubscribeEvent
        static void onRegister(RegisterKeyMappingsEvent event) {
            event.register(OPEN_SKILLS);
            event.register(OPEN_PARTY);
            event.register(OPEN_JOURNAL);
            event.register(PING);
        }
    }

    @EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT)
    static final class Ticks {
        @SubscribeEvent
        static void onTick(ClientTickEvent.Post event) {
            Minecraft minecraft = Minecraft.getInstance();
            while (OPEN_SKILLS.consumeClick()) {
                if (minecraft.screen == null && minecraft.player != null) {
                    minecraft.setScreen(new SkillsScreen());
                }
            }
            while (OPEN_PARTY.consumeClick()) {
                if (minecraft.screen == null && minecraft.player != null) {
                    minecraft.setScreen(new PartyScreen(false));
                }
            }
            ping(minecraft);
            promptForRole(minecraft);
            while (OPEN_JOURNAL.consumeClick()) {
                if (minecraft.screen == null && minecraft.player != null) {
                    // The server answers with the journal, opened at the travel point the player stands by.
                    net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                            new dev.bobquest.network.JournalActionPayload(dev.bobquest.network.JournalActionPayload.Action.OPEN, ""));
                }
            }
        }

        private static boolean pingHeld;

        /** Pings once per press: holding a key down also counts as clicks. */
        private static void ping(Minecraft minecraft) {
            boolean clicked = false;
            while (PING.consumeClick()) {
                clicked = true;
            }
            if (clicked && !pingHeld && minecraft.screen == null && minecraft.player != null) {
                PingMarkers.pingTarget();
            }
            pingHeld = PING.isDown();
        }

        /** Whether this session has already asked for a role, so closing the prompt is respected until the next login. */
        private static boolean askedForRole;

        /** Opens the party screen for a player who is in a party but has never picked a role, once they're in the world. */
        private static void promptForRole(Minecraft minecraft) {
            dev.bobquest.network.PartyStatePayload state = dev.bobquest.network.PartyStatePayload.latest;
            if (!askedForRole && minecraft.player != null && minecraft.screen == null && minecraft.getOverlay() == null
                    && state.inParty() && state.role() == null) {
                askedForRole = true;
                minecraft.setScreen(new PartyScreen(true));
            }
        }

        /** Forget the last server's party, pings, charter and nicknames when leaving it. */
        @SubscribeEvent
        static void onLoggingOut(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
            dev.bobquest.network.PartyStatePayload.latest = dev.bobquest.network.PartyStatePayload.EMPTY;
            dev.bobquest.network.PartyPositionsPayload.latest = dev.bobquest.network.PartyPositionsPayload.EMPTY;
            dev.bobquest.network.PingPayload.SHOWN.clear();
            askedForRole = false;
            dev.bobquest.network.CharterStatePayload.latest = null;
            dev.bobquest.network.JournalStatePayload.latest = dev.bobquest.network.JournalStatePayload.EMPTY;
            dev.bobquest.network.BountyStatePayload.latest = dev.bobquest.network.BountyStatePayload.empty();
            if (net.neoforged.fml.ModList.get().isLoaded("journeymap")) {
                dev.bobquest.journal.compat.JourneyMapMarkers.refresh(dev.bobquest.network.JournalStatePayload.EMPTY);
                dev.bobquest.journal.compat.JourneyMapRegions.clear();
            }
            dev.bobquest.town.Nicknames.CLIENT.clear();
        }
    }
}
