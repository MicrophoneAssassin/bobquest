package dev.bobquest.mixin.magic;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.bobquest.magic.Shields;
import io.redspace.ironsspellbooks.entity.spells.shield.ShieldEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;

/** The shield wall isn't a living thing, so no damage event says what it stops. */
@Mixin(ShieldEntity.class)
public abstract class ShieldEntityMixin {
    @Inject(method = "takeDamage", at = @At("HEAD"))
    private void bobquest$creditCaster(DamageSource source, float amount, Vec3 location, CallbackInfo ci) {
        Shields.onWallHit((ShieldEntity) (Object) this, source, amount);
    }
}
