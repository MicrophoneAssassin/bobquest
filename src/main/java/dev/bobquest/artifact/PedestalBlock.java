package dev.bobquest.artifact;

import com.mojang.serialization.MapCodec;

import dev.bobquest.castle.CastleService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * An artifact's pedestal in the castle courtyard. Empty, it tells a riddle about where its artifact
 * is; use it with that artifact to raise the statue, and after that it tells who brought it. Which
 * ones are filled is saved in the castle, not in the block.
 */
public class PedestalBlock extends Block {
    public static final MapCodec<PedestalBlock> CODEC = simpleCodec(PedestalBlock::new);
    public static final EnumProperty<Artifact> ARTIFACT = EnumProperty.create("artifact", Artifact.class);

    public PedestalBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ARTIFACT, Artifact.DROWNED_BELL));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ARTIFACT);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (Artifact.of(stack) == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (player instanceof ServerPlayer sp) {
            CastleService.offerArtifact(sp, pos, state.getValue(ARTIFACT), stack);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            CastleService.readPedestal(sp, pos, state.getValue(ARTIFACT));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
