package dev.bobquest.mixin.magic;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import dev.bobquest.magic.Spells;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.spells.nature.TouchDigSpell;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/** Marks the block this spell breaks as dug by a spell, so it doesn't train the tool in the caster's hand. */
@Mixin(TouchDigSpell.class)
public abstract class TouchDigSpellMixin {
    @WrapMethod(method = "onCast")
    private void bobquest$digBySpell(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data, Operation<Void> original) {
        Spells.dig(level, () -> original.call(level, spellLevel, caster, source, data));
    }
}
