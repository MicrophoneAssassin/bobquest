package dev.bobquest.encounter;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.bobquest.artifact.Artifact;
import dev.bobquest.gear.Unique;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Who guards a kind of structure and what they guard, from {@code data/<namespace>/encounter/<name>.json}.
 * Structures are plain ids, so one from a mod that isn't installed simply never comes up.
 * {@code loot} lists loot tables from near to far: the second is used 1x the distance step out, and so on.
 * {@code uniques} are the ones most likely to be found here. {@code artifact}, if any, is one the leader may carry.
 */
public record Encounter(List<ResourceLocation> structures, List<Fighter> guards, int minGuards, int maxGuards,
        Fighter leader, List<String> leaderNames, List<ResourceKey<LootTable>> loot, List<Unique> uniques,
        Optional<Artifact> artifact) {

    /** One kind of enemy. {@code health} multiplies its normal health; {@code weight} only matters among guards. */
    public record Fighter(EntityType<?> type, int weight, double health, Map<EquipmentSlot, Item> equipment) {
        public static final Codec<Fighter> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("type").forGetter(Fighter::type),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 1).forGetter(Fighter::weight),
                Codec.doubleRange(0.1, 100).optionalFieldOf("health", 1.0).forGetter(Fighter::health),
                Codec.unboundedMap(EquipmentSlot.CODEC, BuiltInRegistries.ITEM.byNameCodec())
                        .optionalFieldOf("equipment", Map.of()).forGetter(Fighter::equipment)
        ).apply(instance, Fighter::new));
    }

    public static final Codec<Encounter> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.listOf(1, 256).fieldOf("structures").forGetter(Encounter::structures),
            Fighter.CODEC.listOf(1, 64).fieldOf("guards").forGetter(Encounter::guards),
            Codec.intRange(0, 32).fieldOf("min_guards").forGetter(Encounter::minGuards),
            Codec.intRange(0, 32).fieldOf("max_guards").forGetter(Encounter::maxGuards),
            Fighter.CODEC.fieldOf("leader").forGetter(Encounter::leader),
            Codec.STRING.listOf(1, 64).fieldOf("leader_names").forGetter(Encounter::leaderNames),
            ResourceKey.codec(Registries.LOOT_TABLE).listOf(1, 16).fieldOf("loot").forGetter(Encounter::loot),
            Unique.CODEC.listOf().optionalFieldOf("uniques", List.of()).forGetter(Encounter::uniques),
            Artifact.CODEC.optionalFieldOf("artifact").forGetter(Encounter::artifact)
    ).apply(instance, Encounter::new));

    /** How many guards stand at a place this far out (see {@code Coins.distanceFactor}): one more per distance step. */
    public int guardCount(double distanceFactor, RandomSource random) {
        return minGuards + random.nextInt(Math.max(1, maxGuards - minGuards + 1)) + (int) (distanceFactor - 1);
    }

    public Fighter pickGuard(RandomSource random) {
        int roll = random.nextInt(guards.stream().mapToInt(Fighter::weight).sum());
        for (Fighter guard : guards) {
            roll -= guard.weight();
            if (roll < 0) {
                return guard;
            }
        }
        return guards.getLast();
    }

    public ResourceKey<LootTable> lootAt(double distanceFactor) {
        return loot.get(lootStep(distanceFactor));
    }

    /** Which loot table is used this far out, 0 being the nearest. */
    public int lootStep(double distanceFactor) {
        return Math.clamp((int) (distanceFactor - 1), 0, loot.size() - 1);
    }
}
