package dev.bobquest.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import dev.bobquest.Bobquest;
import dev.bobquest.region.Region;
import dev.bobquest.region.RegionBorders;
import dev.bobquest.region.Regions;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /bobquest region: the region you're in, its danger, and the danger where you stand if the biome makes it higher. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class RegionCommand {
    private static final SimpleCommandExceptionType NO_REGIONS = new SimpleCommandExceptionType(
            Component.translatable("bobquest.command.no_regions"));

    private RegionCommand() {
    }

    @SubscribeEvent
    static void onRegister(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("bobquest").then(Commands.literal("region").executes(RegionCommand::show)));
    }

    private static int show(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerLevel level = ctx.getSource().getLevel();
        BlockPos pos = BlockPos.containing(ctx.getSource().getPosition());
        Region region = Regions.at(level, pos);
        if (region == null) {
            throw NO_REGIONS.create();
        }
        int here = Regions.danger(level, pos);
        Component name = Component.literal(Regions.name(level, region)).withStyle(ChatFormatting.GOLD);
        ctx.getSource().sendSuccess(() -> here == region.danger()
                ? Component.translatable("bobquest.region.entering", name, RegionBorders.danger(here))
                : Component.translatable("bobquest.command.region_biome", name, RegionBorders.danger(region.danger()), RegionBorders.danger(here)), false);
        return here;
    }
}
