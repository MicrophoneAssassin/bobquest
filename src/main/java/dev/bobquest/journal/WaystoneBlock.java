package dev.bobquest.journal;

import com.mojang.serialization.MapCodec;

import dev.bobquest.Bobquest;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * A waystone: a travel point anyone can craft and place. It takes the name it was given in an
 * anvil, otherwise "Waystone" until its owner renames it in the journal. Using it opens the
 * journal on the travel tab. Only its owner or an operator can break it (only operators for the
 * tavern's); explosions can't.
 */
public class WaystoneBlock extends Block {
    public static final MapCodec<WaystoneBlock> CODEC = simpleCodec(WaystoneBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 3, 15),
            Block.box(4, 3, 4, 12, 12, 12),
            Block.box(2, 12, 2, 14, 16, 14));

    public WaystoneBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (level instanceof ServerLevel && placer instanceof ServerPlayer player) {
            Component custom = stack.get(DataComponents.CUSTOM_NAME);
            Waystones.Waystone w = Travel.place(player, pos, custom == null ? "" : custom.getString());
            player.displayClientMessage(Component.translatable(custom == null ? "bobquest.waystone.placed_unnamed" : "bobquest.waystone.placed",
                    Component.literal(w.name()).withStyle(ChatFormatting.AQUA),
                    Component.keybind("key.bobquest.open_journal").withStyle(ChatFormatting.WHITE)), false);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
            // The castle's waystone is a travel point of its own.
            boolean castle = dev.bobquest.castle.Castle.at(server, pos) != null;
            if (!castle && Travel.waystones(server.getServer()).at(server.dimension(), pos) == null) {
                // A waystone set with a command: it registers the first time someone uses it.
                Travel.place(sp, pos, "");
            }
            Travel.visit(sp);
            Journal.open(sp);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server) {
            Travel.removed(server, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @EventBusSubscriber(modid = Bobquest.MODID)
    static final class Guard {
        /** Only the owner or an operator may take a waystone down. */
        @SubscribeEvent
        static void onBreak(BlockEvent.BreakEvent event) {
            if (event.getState().getBlock() instanceof WaystoneBlock && event.getPlayer() instanceof ServerPlayer player
                    && event.getLevel() instanceof ServerLevel level) {
                Waystones.Waystone w = Travel.waystones(level.getServer()).at(level.dimension(), event.getPos());
                if (w != null && !Travel.canManage(player, w)) {
                    player.displayClientMessage(Component.translatable("bobquest.waystone.not_owner").withStyle(ChatFormatting.RED), true);
                    event.setCanceled(true);
                }
            }
        }
    }
}
