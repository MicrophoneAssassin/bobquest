package dev.bobquest.mixin.magic;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import dev.bobquest.magic.Shields;
import io.redspace.ironsspellbooks.spells.evocation.ShieldSpell;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/** The shield wall doesn't know who made it, so note it as it appears. */
@Mixin(ShieldSpell.class)
public abstract class ShieldSpellMixin {
    @WrapOperation(method = "onCast", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean bobquest$rememberCaster(Level level, Entity wall, Operation<Boolean> original, @Local(argsOnly = true) LivingEntity caster) {
        Shields.setWallCaster(wall, caster);
        return original.call(level, wall);
    }
}
