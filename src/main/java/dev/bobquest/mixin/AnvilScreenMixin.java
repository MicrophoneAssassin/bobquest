package dev.bobquest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import dev.bobquest.perk.EnchantingPerks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;

/** Frugal Anvil on the client: show the cost instead of "Too Expensive" up to the player's own limit. */
@Mixin(AnvilScreen.class)
public abstract class AnvilScreenMixin {
    @ModifyConstant(method = "renderLabels", constant = @Constant(intValue = 40))
    private int bobquest$tooExpensive(int limit) {
        return EnchantingPerks.tooExpensiveAt(Minecraft.getInstance().player);
    }
}
