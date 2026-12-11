package dev.bobquest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.bobquest.perk.EnchantingPerks;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;

/**
 * Attuned: the table picks enchantments with extra power for this player, at the same level cost.
 * Also records the option clicked, for Enchanting XP and lapis refunds.
 */
@Mixin(EnchantmentMenu.class)
public abstract class EnchantmentMenuMixin {
    @Unique
    private Player bobquest$player;

    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
            at = @At("TAIL"))
    private void bobquest$rememberPlayer(int containerId, Inventory inventory, ContainerLevelAccess access, CallbackInfo ci) {
        this.bobquest$player = inventory.player;
    }

    /** Remember which option was clicked and its cost: the table clears its costs before the enchant event. */
    @Inject(method = "clickMenuButton", at = @At("HEAD"))
    private void bobquest$rememberChoice(Player player, int option, CallbackInfoReturnable<Boolean> cir) {
        EnchantingPerks.rememberChoice(player, option, ((EnchantmentMenu) (Object) this).costs);
    }

    @ModifyVariable(method = "getEnchantmentList", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int bobquest$attuned(int power) {
        return EnchantingPerks.tablePower(this.bobquest$player, power);
    }
}
