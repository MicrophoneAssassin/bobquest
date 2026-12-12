package dev.bobquest.command;

import dev.bobquest.Bobquest;
import dev.bobquest.dungeon.DungeonWarp;
import net.minecraft.commands.Commands;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /bobquest leave: back to the dungeon's entrance, once a main chest has been opened. Everyone can use it; the chat link runs it. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class LeaveCommand {
    private LeaveCommand() {
    }

    @SubscribeEvent
    static void onRegister(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("bobquest").then(Commands.literal("leave")
                .executes(ctx -> DungeonWarp.leave(ctx.getSource().getPlayerOrException()) ? 1 : 0)));
    }
}
