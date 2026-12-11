package dev.bobquest.town;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import dev.bobquest.Bobquest;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Nicknames being shown right now. A player's display name (chat and the name over their head)
 * becomes their nickname in gold while they stand in the town that gave it; the tab list shows
 * the nickname with the real name after it. The server and client keep separate maps because a
 * single-player game runs both in one process.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class Nicknames {
    public static final Map<UUID, String> SERVER = new ConcurrentHashMap<>();
    public static final Map<UUID, String> CLIENT = new ConcurrentHashMap<>();

    private Nicknames() {
    }

    public static Component styled(String nick) {
        return Component.literal(nick).withStyle(ChatFormatting.GOLD);
    }

    @SubscribeEvent
    static void onNameFormat(PlayerEvent.NameFormat event) {
        Map<UUID, String> map = event.getEntity().level().isClientSide ? CLIENT : SERVER;
        String nick = map.get(event.getEntity().getUUID());
        if (nick != null) {
            event.setDisplayname(styled(nick));
        }
    }

    @SubscribeEvent
    static void onTabListName(PlayerEvent.TabListNameFormat event) {
        String nick = SERVER.get(event.getEntity().getUUID());
        if (nick != null) {
            event.setDisplayName(styled(nick).copy().append(Component.literal(" (" + event.getEntity().getGameProfile().getName() + ")")
                    .withStyle(ChatFormatting.GRAY)));
        }
    }
}
