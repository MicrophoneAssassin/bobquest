package dev.bobquest.registry;

import java.util.function.Supplier;

import dev.bobquest.Bobquest;
import dev.bobquest.cooking.CookingPotRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipes {
    private static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, Bobquest.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, Bobquest.MODID);

    public static final Supplier<RecipeType<CookingPotRecipe>> COOKING_POT =
            TYPES.register("cooking_pot", () -> RecipeType.simple(Bobquest.id("cooking_pot")));
    public static final Supplier<RecipeSerializer<CookingPotRecipe>> COOKING_POT_SERIALIZER =
            SERIALIZERS.register("cooking_pot", CookingPotRecipe.Serializer::new);

    private ModRecipes() {
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        SERIALIZERS.register(modBus);
    }
}
