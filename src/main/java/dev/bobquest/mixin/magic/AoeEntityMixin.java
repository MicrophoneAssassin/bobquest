package dev.bobquest.mixin.magic;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.bobquest.magic.Spells;
import io.redspace.ironsspellbooks.entity.spells.AoeEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;

/** Clouds, quakes and the like only ask about teams here, and some poison without asking again. Healing circles have their own check. */
@Mixin(AoeEntity.class)
public abstract class AoeEntityMixin {
    @Inject(method = "canHitEntity", at = @At("HEAD"), cancellable = true)
    private void bobquest$sparePartyMembers(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (Spells.inOneParty(((Projectile) (Object) this).getOwner(), target)) {
            cir.setReturnValue(false);
        }
    }
}
