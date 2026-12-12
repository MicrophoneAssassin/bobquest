package dev.bobquest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import dev.bobquest.gear.Unique;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Gossamer: cobwebs, berry bushes and powder snow don't slow the wearer. On both sides, since players move themselves. No event for it. */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @ModifyVariable(method = "makeStuckInBlock", at = @At("HEAD"), argsOnly = true)
    private Vec3 bobquest$gossamer(Vec3 slowdown) {
        // Zero is how the game says "not stuck".
        return Unique.GOSSAMER.isWornBy((Player) (Object) this) ? Vec3.ZERO : slowdown;
    }
}
