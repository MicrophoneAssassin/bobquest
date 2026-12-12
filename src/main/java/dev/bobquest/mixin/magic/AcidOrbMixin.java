package dev.bobquest.mixin.magic;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;

import dev.bobquest.magic.Spells;
import io.redspace.ironsspellbooks.entity.spells.acid_orb.AcidOrb;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;

/** The acid splash eats armor without asking who is a friend. */
@Mixin(AcidOrb.class)
public abstract class AcidOrbMixin {
    @WrapWithCondition(method = "onHit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean bobquest$sparePartyMembers(LivingEntity target, MobEffectInstance effect) {
        return !Spells.inOneParty(((Projectile) (Object) this).getOwner(), target);
    }
}
