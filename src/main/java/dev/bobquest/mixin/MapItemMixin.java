package dev.bobquest.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A held map fills in the land around its holder, and vanilla makes the server wait for any of it that
 * isn't generated yet. New players get the castle map in a brand-new world, where that's most of it.
 * Land that isn't loaded is skipped instead; the map comes back to it a moment later.
 */
@Mixin(MapItem.class)
public abstract class MapItemMixin {
    @WrapOperation(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getChunk(II)Lnet/minecraft/world/level/chunk/LevelChunk;"))
    private LevelChunk bobquest$onlyLoaded(Level level, int x, int z, Operation<LevelChunk> original,
                                           @Share("empty") LocalRef<LevelChunk> empty) {
        if (level.getChunkSource().getChunkNow(x, z) != null) {
            return original.call(level, x, z);
        }
        if (empty.get() == null) {
            empty.set(new EmptyLevelChunk(level, new ChunkPos(x, z),
                    level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.PLAINS)));
        }
        return empty.get();
    }
}
