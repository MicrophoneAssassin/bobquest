package dev.bobquest.town;

import com.mojang.serialization.MapCodec;

import dev.bobquest.Bobquest;
import dev.bobquest.network.CharterStatePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The town charter. Placing it claims the village or town around it (or founds a new one on open
 * land); a charter renamed in an anvil names the town, otherwise the founder names it on the
 * screen that opens. Using it opens the town screen. Only the founder or an operator can break it,
 * which ends the town; explosions can't.
 */
public class CharterBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<CharterBlock> CODEC = simpleCodec(CharterBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0, 0, 0, 16, 2, 16),
            Block.box(4, 2, 4, 12, 13, 12),
            Block.box(0, 13, 0, 16, 16, 16));

    public CharterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (context.getLevel() instanceof ServerLevel level) {
            Component why = TownService.cannotFound(level, context.getClickedPos());
            if (why != null) {
                if (context.getPlayer() != null) {
                    context.getPlayer().displayClientMessage(why.copy().withStyle(ChatFormatting.RED), false);
                }
                return null;
            }
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (level instanceof ServerLevel server && placer instanceof ServerPlayer player) {
            Component custom = stack.get(DataComponents.CUSTOM_NAME);
            Town town = TownService.found(player, server, pos, custom == null ? "" : custom.getString());
            if (town == null) {
                level.removeBlock(pos, false);
                if (!player.getAbilities().instabuild) {
                    player.getInventory().placeItemBackInInventory(stack.copyWithCount(1));
                }
            } else {
                open(player, town, custom == null);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
            Town town = TownService.towns(server.getServer()).byCharter(server.dimension(), pos);
            if (town == null) {
                // A charter set with a command: it founds its town the first time someone uses it.
                town = TownService.found(sp, server, pos, "");
                if (town == null) {
                    return InteractionResult.CONSUME;
                }
            }
            open(sp, town, false);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }

    /** Sends the town's state to the player and opens the screen; {@code naming} focuses the name box. */
    public static void open(ServerPlayer player, Town town, boolean naming) {
        if (TownService.canSend(player)) {
            PacketDistributor.sendToPlayer(player, CharterStatePayload.of(player, town, naming ? CharterStatePayload.OPEN_NAMING : CharterStatePayload.OPEN));
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server) {
            Town town = TownService.towns(server.getServer()).byCharter(server.dimension(), pos);
            if (town != null) {
                TownService.disband(server, town);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @EventBusSubscriber(modid = Bobquest.MODID)
    static final class Guard {
        /** Only the founder or an operator may take a charter down. */
        @SubscribeEvent
        static void onBreak(BlockEvent.BreakEvent event) {
            if (event.getState().getBlock() instanceof CharterBlock && event.getPlayer() instanceof ServerPlayer player
                    && event.getLevel() instanceof ServerLevel level) {
                Town town = TownService.towns(level.getServer()).byCharter(level.dimension(), event.getPos());
                if (town != null && !TownService.canManage(player, town)) {
                    player.displayClientMessage(Component.translatable("bobquest.town.not_founder", town.founderName()).withStyle(ChatFormatting.RED), true);
                    event.setCanceled(true);
                }
            }
        }
    }
}
