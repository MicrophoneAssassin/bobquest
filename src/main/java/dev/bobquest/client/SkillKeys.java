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

/** The keys that open the skills screen (K), the party screen (O) and the journal (I); all can be changed in Controls. */
public final class SkillKeys {
    public static final KeyMapping OPEN_SKILLS = new KeyMapping("key.bobquest.skills", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.bobquest");
    public static final KeyMapping OPEN_PARTY = new KeyMapping("key.bobquest.party", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, "key.categories.bobquest");
    // Not J: that is JourneyMap's. The name was "key.bobquest.journal" while it was J; a new name means saved J bindings are dropped.
    public static final KeyMapping OPEN_JOURNAL = new KeyMapping("key.bobquest.open_journal", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, "key.categories.bobquest");

    private SkillKeys() {
    }

    @EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Registration {
        @SubscribeEvent
        static void onRegister(RegisterKeyMappingsEvent event) {
            event.register(OPEN_SKILLS);
            event.register(OPEN_PARTY);
            event.register(OPEN_JOURNAL);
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
                    minecraft.setScreen(new PartyScreen());
                }
            }
            while (OPEN_JOURNAL.consumeClick()) {
                if (minecraft.screen == null && minecraft.player != null) {
                    // The server answers with the journal, opened at the travel point the player stands by.
                    net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                            new dev.bobquest.network.JournalActionPayload(dev.bobquest.network.JournalActionPayload.Action.OPEN, ""));
                }
            }
        }

        /** Forget the last server's party, charter and nicknames when leaving it. */
        @SubscribeEvent
        static void onLoggingOut(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
            dev.bobquest.network.PartyStatePayload.latest = dev.bobquest.network.PartyStatePayload.EMPTY;
            dev.bobquest.network.CharterStatePayload.latest = null;
            dev.bobquest.network.JournalStatePayload.latest = dev.bobquest.network.JournalStatePayload.EMPTY;
            if (net.neoforged.fml.ModList.get().isLoaded("journeymap")) {
                dev.bobquest.journal.compat.JourneyMapMarkers.refresh(dev.bobquest.network.JournalStatePayload.EMPTY);
            }
            dev.bobquest.town.Nicknames.CLIENT.clear();
        }
    }
}
