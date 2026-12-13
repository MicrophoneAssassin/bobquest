package dev.bobquest.registry;

import com.mojang.serialization.Codec;

import dev.bobquest.Bobquest;
import dev.bobquest.alchemy.IngredientEffect;
import dev.bobquest.cooking.MealBuff;
import dev.bobquest.skill.SkillXp;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.dimension.DimensionType;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

public final class ModDataMaps {
    /**
     * data/bobquest/data_maps/block/block_xp.json: which blocks give which skill XP.
     * Synced so the client knows which blocks speed perks apply to.
     */
    public static final DataMapType<Block, SkillXp> BLOCK_XP =
            DataMapType.builder(Bobquest.id("block_xp"), Registries.BLOCK, SkillXp.CODEC)
                    .synced(SkillXp.CODEC, false)
                    .build();

    /**
     * data/bobquest/data_maps/item/ingredient.json: alchemy ingredients and their one effect.
     * Synced so the client can check brewing stand slots and show tooltips.
     */
    public static final DataMapType<Item, IngredientEffect> INGREDIENT =
            DataMapType.builder(Bobquest.id("ingredient"), Registries.ITEM, IngredientEffect.CODEC)
                    .synced(IngredientEffect.CODEC, false)
                    .build();

    /** data/bobquest/data_maps/item/meal_buff.json: foods that give a meal buff when eaten. */
    public static final DataMapType<Item, MealBuff> MEAL_BUFF =
            DataMapType.builder(Bobquest.id("meal_buff"), Registries.ITEM, MealBuff.CODEC).build();

    /**
     * data/bobquest/data_maps/dimension_type/danger.json: the danger level around the middle of a dimension, which
     * goes up from there (see {@link dev.bobquest.region.Regions}). Dimensions that aren't listed have no regions.
     */
    public static final DataMapType<DimensionType, Integer> DIMENSION_DANGER =
            DataMapType.builder(Bobquest.id("danger"), Registries.DIMENSION_TYPE, Codec.intRange(1, 100)).build();

    /** data/bobquest/data_maps/worldgen/biome/danger.json: biomes that are always at least this dangerous. */
    public static final DataMapType<Biome, Integer> BIOME_DANGER =
            DataMapType.builder(Bobquest.id("danger"), Registries.BIOME, Codec.intRange(1, 100)).build();

    private ModDataMaps() {
    }

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(BLOCK_XP);
        event.register(INGREDIENT);
        event.register(MEAL_BUFF);
        event.register(DIMENSION_DANGER);
        event.register(BIOME_DANGER);
    }
}
