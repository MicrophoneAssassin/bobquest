package dev.bobquest.mixin.magic;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.bobquest.magic.Spells;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.world.entity.Entity;

/** Iron's asks this before most harmful spells touch anyone. Party members count as friends, as a team would. */
@Mixin(DamageSources.class)
public abstract class DamageSourcesMixin {
    @Inject(method = "isFriendlyFireBetween", at = @At("HEAD"), cancellable = true)
    private static void bobquest$partyMembersAreFriends(Entity attacker, Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (Spells.inOneParty(attacker, target)) {
            cir.setReturnValue(true);
        }
    }
}
