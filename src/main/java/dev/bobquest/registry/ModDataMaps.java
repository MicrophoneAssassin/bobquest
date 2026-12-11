package dev.bobquest.registry;

import dev.bobquest.Bobquest;
import dev.bobquest.alchemy.IngredientEffect;
import dev.bobquest.cooking.MealBuff;
import dev.bobquest.skill.SkillXp;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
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

    private ModDataMaps() {
    }

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(BLOCK_XP);
        event.register(INGREDIENT);
        event.register(MEAL_BUFF);
    }
}
