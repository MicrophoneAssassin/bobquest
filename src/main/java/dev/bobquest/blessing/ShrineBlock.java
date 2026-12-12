package dev.bobquest.blessing;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A shrine's altar. Using it with an empty hand (or any item that does nothing on a block) gives
 * its blessing, replacing the one the player carries. Shrines can't be broken in survival, so they
 * stay where the world put them; place one with {@code /setblock ~ ~ ~ bobquest:shrine[blessing=night]}.
 */
public class ShrineBlock extends Block {
    public static final MapCodec<ShrineBlock> CODEC = simpleCodec(ShrineBlock::new);
    public static final EnumProperty<Blessing> BLESSING = EnumProperty.create("blessing", Blessing.class);
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 3, 15),
            Block.box(3, 3, 3, 13, 11, 13),
            Block.box(1, 11, 1, 15, 14, 15),
            Block.box(5, 14, 5, 11, 16, 11));

    public ShrineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BLESSING, Blessing.STONE));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BLESSING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        pray((ServerPlayer) player, pos, state.getValue(BLESSING));
        return InteractionResult.CONSUME;
    }

    /** Gives the blessing with a message, sound and a puff of particles. Returns whether it was new. */
    public static boolean pray(ServerPlayer player, BlockPos pos, Blessing blessing) {
        boolean granted = Blessings.bless(player, blessing);
        player.displayClientMessage(Blessings.message(blessing, granted), true);
        if (granted) {
            player.sendSystemMessage(Component.translatable("bobquest.shrine.lasts").withStyle(ChatFormatting.GRAY));
            ServerLevel level = player.serverLevel();
            level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.8f, 1.2f);
            level.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5,
                    40, 0.4, 0.4, 0.4, 0.6);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1, player.getZ(),
                    10, 0.4, 0.6, 0.4, 0);
        }
        return granted;
    }
}
