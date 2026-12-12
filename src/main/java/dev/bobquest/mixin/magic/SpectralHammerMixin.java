package dev.bobquest.mixin.magic;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import dev.bobquest.magic.Spells;
import io.redspace.ironsspellbooks.entity.spells.spectral_hammer.SpectralHammer;
import net.minecraft.world.entity.Entity;

/** The hammer breaks its blocks a moment after the cast, in the caster's name. See {@link TouchDigSpellMixin}. */
@Mixin(SpectralHammer.class)
public abstract class SpectralHammerMixin {
    @WrapMethod(method = "tick")
    private void bobquest$digBySpell(Operation<Void> original) {
        Spells.dig(((Entity) (Object) this).level(), () -> original.call());
    }
}
