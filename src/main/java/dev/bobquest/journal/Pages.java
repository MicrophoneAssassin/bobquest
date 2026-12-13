package dev.bobquest.journal;

import dev.bobquest.network.JournalPagesPayload;
import dev.bobquest.registry.ModAttachments;
import dev.bobquest.town.TownService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.neoforged.neoforge.network.PacketDistributor;

/** A player's own pins and notes. Each method says whether it changed anything, and sends the client how things now are. */
public final class Pages {
    private Pages() {
    }

    public static PagesData data(ServerPlayer player) {
        return player.getData(ModAttachments.PAGES.get());
    }

    /** Pins the spot the player stands on. An empty name becomes "Pin" and a number. */
    public static boolean addPin(ServerPlayer player, String name, PinColor color) {
        PagesData data = data(player);
        if (data.pins().size() >= PagesData.MAX_PINS) {
            player.displayClientMessage(Component.translatable("bobquest.pin.full", PagesData.MAX_PINS), true);
            return done(player, false);
        }
        String clean = TownService.clean(name, PagesData.MAX_PIN_NAME);
        if (clean.isEmpty()) {
            clean = Component.translatable("bobquest.pin.default_name", data.pins().size() + 1).getString();
        }
        data.addPin(clean, color, player.level().dimension(), player.blockPosition());
        return done(player, true);
    }

    /** Renames and recolors a pin; an empty name keeps the old one. */
    public static boolean editPin(ServerPlayer player, int id, String name, PinColor color) {
        return done(player, data(player).editPin(id, TownService.clean(name, PagesData.MAX_PIN_NAME), color));
    }

    public static boolean removePin(ServerPlayer player, int id) {
        return done(player, data(player).removePin(id));
    }

    /** Saves a note; id 0 is a new one. Blank text changes nothing, so a note is only lost by deleting it. */
    public static boolean saveNote(ServerPlayer player, int id, String text) {
        String clean = StringUtil.filterText(text, true).strip();
        if (clean.isEmpty()) {
            return done(player, false);
        }
        if (clean.length() > PagesData.MAX_NOTE) {
            clean = clean.substring(0, PagesData.MAX_NOTE);
        }
        PagesData data = data(player);
        if (id != 0) {
            return done(player, data.editNote(id, clean));
        }
        if (data.notes().size() >= PagesData.MAX_NOTES) {
            player.displayClientMessage(Component.translatable("bobquest.note.full", PagesData.MAX_NOTES), true);
            return done(player, false);
        }
        data.addNote(clean);
        return done(player, true);
    }

    public static boolean removeNote(ServerPlayer player, int id) {
        return done(player, data(player).removeNote(id));
    }

    private static boolean done(ServerPlayer player, boolean changed) {
        sync(player);
        return changed;
    }

    public static void sync(ServerPlayer player) {
        if (TownService.canSend(player)) {
            PacketDistributor.sendToPlayer(player, JournalPagesPayload.of(player));
        }
    }
}
