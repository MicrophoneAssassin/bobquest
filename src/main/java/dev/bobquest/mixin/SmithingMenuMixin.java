package dev.bobquest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.bobquest.skill.SkillEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;

/** Smithing XP for netherite upgrades and armor trims. NeoForge has no event for the smithing table. */
@Mixin(SmithingMenu.class)
public abstract class SmithingMenuMixin {
    @Inject(method = "onTake", at = @At("HEAD"))
    private void bobquest$smithingXp(Player player, ItemStack result, CallbackInfo ci) {
        SkillEvents.onSmithingTable(player, result);
    }
}
