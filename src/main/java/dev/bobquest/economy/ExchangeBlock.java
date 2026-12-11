package dev.bobquest.economy;

import com.mojang.serialization.MapCodec;

import dev.bobquest.Config;
import dev.bobquest.castle.CastlePerks;
import dev.bobquest.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Swaps emeralds and coins at fixed rates. Right-click with emeralds to sell them (capped per
 * player per day, so villager farms can't flood the economy); right-click with a coin to buy
 * one emerald, or sneak to buy as many as you can afford, up to a stack. Empty-handed shows the rates.
 */
public class ExchangeBlock extends Block {
    public static final MapCodec<ExchangeBlock> CODEC = simpleCodec(ExchangeBlock::new);
    private static final long DAY_TICKS = 24000;

    public ExchangeBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        boolean emerald = stack.is(Items.EMERALD);
        if (!emerald && Coin.of(stack) == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (emerald) {
                sell(serverPlayer, stack);
            } else {
                buy(serverPlayer, serverPlayer.isShiftKeyDown() ? Items.EMERALD.getDefaultMaxStackSize() : 1);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendSystemMessage(Component.translatable("bobquest.exchange.rates",
                    Config.EMERALD_SELL_COPPER.get(), Config.EMERALD_BUY_COPPER.get(), remaining(serverPlayer)));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Sells as many emeralds from the held stack as today's allowance permits. Returns how many. */
    public static int sell(ServerPlayer player, ItemStack emeralds) {
        int count = Math.min(emeralds.getCount(), remaining(player));
        if (count <= 0) {
            player.sendSystemMessage(Component.translatable("bobquest.exchange.limit",
                    limit(player)).withStyle(ChatFormatting.RED));
            return 0;
        }
        emeralds.shrink(count);
        data(player).recordSale(today(player), count);
        Coins.give(player, count * Config.EMERALD_SELL_COPPER.get());
        chime(player);
        return count;
    }

    /** Buys up to {@code wanted} emeralds with the player's coins. Returns how many. */
    public static int buy(ServerPlayer player, int wanted) {
        int price = Config.EMERALD_BUY_COPPER.get();
        int count = Math.min(wanted, Coins.total(player) / price);
        if (count <= 0 || !Coins.take(player, count * price)) {
            player.sendSystemMessage(Component.translatable("bobquest.exchange.too_poor", price).withStyle(ChatFormatting.RED));
            return 0;
        }
        ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(Items.EMERALD, count));
        chime(player);
        return count;
    }

    /** Emeralds the player may still sell today. */
    public static int remaining(ServerPlayer player) {
        return Math.max(0, limit(player) - data(player).soldOn(today(player)));
    }

    /** Emeralds a player may sell each day; more once the castle's treasury is restored. */
    public static int limit(ServerPlayer player) {
        return Config.EMERALDS_PER_DAY.get() * CastlePerks.emeraldLimit(player.server);
    }

    private static ExchangeData data(ServerPlayer player) {
        return player.getData(ModAttachments.EXCHANGE);
    }

    private static long today(ServerPlayer player) {
        return player.serverLevel().getGameTime() / DAY_TICKS;
    }

    private static void chime(ServerPlayer player) {
        player.level().playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 1.4f);
    }
}
