package dev.bobquest.castle;

import com.mojang.serialization.MapCodec;

import dev.bobquest.economy.Coins;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The castle forge's repair service: using it with a damaged item says what mending it costs, and
 * sneaking while using it pays and mends it fully. Enchantments stay and no levels are spent.
 */
public class MasterAnvilBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<MasterAnvilBlock> CODEC = simpleCodec(MasterAnvilBlock::new);
    /** How much durability one copper mends. */
    public static final int DURABILITY_PER_COPPER = 40;
    private static final VoxelShape BASE = Block.box(2, 0, 2, 14, 4, 14);
    private static final VoxelShape ALONG_X = Shapes.or(BASE, Block.box(4, 4, 5, 12, 10, 11), Block.box(0, 10, 3, 16, 16, 13));
    private static final VoxelShape ALONG_Z = Shapes.or(BASE, Block.box(5, 4, 4, 11, 10, 12), Block.box(3, 10, 0, 13, 16, 16));

    public MasterAnvilBlock(Properties properties) {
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
        return state.getValue(FACING).getAxis() == Direction.Axis.X ? ALONG_X : ALONG_Z;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!stack.isDamaged()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (player instanceof ServerPlayer sp) {
            if (sp.isShiftKeyDown()) {
                repair(sp, stack);
            } else {
                sp.displayClientMessage(Component.translatable("bobquest.master_anvil.price", stack.getHoverName(), Coins.describe(price(stack))), true);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.translatable("bobquest.master_anvil.help", DURABILITY_PER_COPPER), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** What mending an item costs, in copper. */
    public static int price(ItemStack stack) {
        return Math.ceilDiv(stack.getDamageValue(), DURABILITY_PER_COPPER);
    }

    /** Mends the item for coins. Returns false if it's whole or the player can't pay. */
    public static boolean repair(ServerPlayer player, ItemStack stack) {
        int price = price(stack);
        if (price <= 0) {
            return false;
        }
        if (!Coins.take(player, price)) {
            player.displayClientMessage(Component.translatable("bobquest.master_anvil.too_poor", stack.getHoverName(), Coins.describe(price))
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        stack.setDamageValue(0);
        player.displayClientMessage(Component.translatable("bobquest.master_anvil.done", stack.getHoverName(), Coins.describe(price))
                .withStyle(ChatFormatting.GREEN), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.7f, 1.1f);
        return true;
    }
}
