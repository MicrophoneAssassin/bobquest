package dev.bobquest.encounter;

import com.mojang.serialization.MapCodec;

import dev.bobquest.encounter.EncounterData.Site;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A guarded place's stash. Sealed until the leader dies; then each player finds their own share in it. */
public class StashBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<StashBlock> CODEC = simpleCodec(StashBlock::new);
    /** Only for looks: whether it really opens is up to {@link EncounterData}. */
    public static final BooleanProperty LOCKED = BlockStateProperties.LOCKED;
    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 14, 15);

    public StashBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LOCKED, true));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LOCKED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player user, BlockHitResult hit) {
        if (world instanceof ServerLevel level && user instanceof ServerPlayer player) {
            Site site = EncounterData.get(level.getServer()).withStash(level.dimension(), pos);
            SimpleContainer share = site == null ? null : EncounterService.openShare(level, site, player);
            if (share != null) {
                player.openMenu(new SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory, share),
                        Component.translatable("block.bobquest.stash")));
                level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.5f, 0.9f);
            } else {
                player.displayClientMessage(site == null ? Component.translatable("bobquest.encounter.sealed")
                        : Component.translatable("bobquest.encounter.sealed_by", site.leaderName()), true);
                level.playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1, 1);
            }
        }
        return InteractionResult.sidedSuccess(world.isClientSide);
    }
}
