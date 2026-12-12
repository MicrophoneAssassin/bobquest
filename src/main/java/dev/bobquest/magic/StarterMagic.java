package dev.bobquest.magic;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.command.TestingCommand;
import dev.bobquest.town.TownService;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Gives every player a Mage's Pack once: new players when they first appear, others the next time they log in. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class StarterMagic {
    public static final String KIT = "mage";
    private static final String GIVEN = Bobquest.MODID + ":starter_magic";

    private StarterMagic() {
    }

    @SubscribeEvent
    static void onLogIn(PlayerEvent.PlayerLoggedInEvent event) {
        // Stand-in players in tests can't take our packets, and would get items the tests don't expect.
        if (event.getEntity() instanceof ServerPlayer player && Config.STARTER_MAGIC.get() && TownService.canSend(player)) {
            welcome(player);
        }
    }

    /** Hands over the pack unless this player has had it. Returns whether they got it. */
    public static boolean welcome(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        CompoundTag kept = data.getCompound(Player.PERSISTED_NBT_TAG); // the part that is kept through death
        if (kept.getBoolean(GIVEN)) {
            return false;
        }
        kept.putBoolean(GIVEN, true);
        data.put(Player.PERSISTED_NBT_TAG, kept);
        TestingCommand.giveKit(player, KIT);
        player.sendSystemMessage(Component.translatable("bobquest.magic.welcome",
                Component.keybind("key.irons_spellbooks.spell_wheel").withStyle(ChatFormatting.AQUA),
                Component.keybind("key.irons_spellbooks.spellbook_cast").withStyle(ChatFormatting.AQUA)));
        return true;
    }
}
