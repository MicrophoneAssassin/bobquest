package dev.bobquest.economy;

import dev.bobquest.Bobquest;
import dev.bobquest.castle.MasterAnvilBlock;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Minecraft skips a block when a sneaking player uses it with something in hand. The coin exchange
 * (sneak to buy many) and the castle's master anvil (sneak to pay) want those clicks.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class SneakUse {
    private SneakUse() {
    }

    @SubscribeEvent
    static void onUseOnBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity().isSecondaryUseActive()
                && wants(event.getLevel().getBlockState(event.getPos()).getBlock(), event.getItemStack())) {
            event.setUseBlock(TriState.TRUE);
        }
    }

    private static boolean wants(Block block, ItemStack stack) {
        return block instanceof ExchangeBlock && (stack.is(Items.EMERALD) || Coin.of(stack) != null)
                || block instanceof MasterAnvilBlock && stack.isDamaged();
    }
}
