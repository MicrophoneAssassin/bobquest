package dev.bobquest.gear;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Extra loot for chests in one kind of place (a structure tag such as {@code #bobquest:dungeons}), whichever mod the
 * place is from. {@code loot} lists loot tables from near to far, one per distance step, like an encounter's.
 */
public record PlaceLoot(TagKey<Structure> structures, double chance, List<ResourceKey<LootTable>> loot) {
    public static final Codec<PlaceLoot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            TagKey.hashedCodec(Registries.STRUCTURE).fieldOf("structures").forGetter(PlaceLoot::structures),
            Codec.doubleRange(0, 1).fieldOf("chance").forGetter(PlaceLoot::chance),
            ExtraCodecs.nonEmptyList(ResourceKey.codec(Registries.LOOT_TABLE).listOf()).fieldOf("loot").forGetter(PlaceLoot::loot)
    ).apply(instance, PlaceLoot::new));

    /** Adds this loot to {@code out} if the chest stands in such a place and is lucky. */
    @SuppressWarnings("deprecation") // the raw roll skips the loot modifiers, which already run on the chest's own loot
    public void roll(LootContext context, BlockPos chest, double distanceFactor, List<ItemStack> out) {
        ServerLevel level = context.getLevel();
        if (context.getRandom().nextDouble() >= chance
                || !level.structureManager().getStructureWithPieceAt(chest, structures).isValid()) {
            return;
        }
        level.getServer().reloadableRegistries().getLootTable(tableAt(distanceFactor))
                .getRandomItemsRaw(context, LootTable.createStackSplitter(level, out::add));
    }

    /** The loot table used this far out (see {@code Coins.distanceFactor}). */
    public ResourceKey<LootTable> tableAt(double distanceFactor) {
        return loot.get(Math.clamp((int) (distanceFactor - 1), 0, loot.size() - 1));
    }
}
