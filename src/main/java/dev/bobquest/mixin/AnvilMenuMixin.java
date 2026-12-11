package dev.bobquest.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import dev.bobquest.perk.EnchantingPerks;
import dev.bobquest.perk.SmithingPerks;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;

/** Anvil perks: Thrifty Repairs (cost), Frugal Anvil (Too Expensive limit) and Overcharge (max level). */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin extends ItemCombinerMenu {
    @Shadow
    @Final
    private DataSlot cost;

    private AnvilMenuMixin(MenuType<?> type, int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(type, containerId, inventory, access);
    }

    /** The second 40 in createResult is the "Too Expensive" check (the first caps rename-only costs). */
    @ModifyConstant(method = "createResult", constant = @Constant(intValue = 40, ordinal = 1))
    private int bobquest$tooExpensive(int limit) {
        return EnchantingPerks.tooExpensiveAt(this.player);
    }

    @ModifyExpressionValue(method = "createResult",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/Enchantment;getMaxLevel()I"))
    private int bobquest$overcharge(int maxLevel) {
        return EnchantingPerks.anvilMaxLevel(this.player, maxLevel);
    }

    @Inject(method = "createResult", at = @At("TAIL"))
    private void bobquest$thriftyRepairs(CallbackInfo ci) {
        if (!this.resultSlots.getItem(0).isEmpty()) {
            this.cost.set(SmithingPerks.anvilCost(this.player, this.cost.get()));
        }
    }
}
