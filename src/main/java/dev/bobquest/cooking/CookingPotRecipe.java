package dev.bobquest.cooking;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.bobquest.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.RecipeMatcher;

/**
 * A cooking pot recipe (data/bobquest/recipe/*.json, type bobquest:cooking_pot): the exact set of
 * ingredients, in any order, cooks into the result. {@code xp} is the Cooking XP for one batch.
 */
public record CookingPotRecipe(NonNullList<Ingredient> ingredients, ItemStack result, int cookingTime, float xp)
        implements Recipe<CookingPotRecipe.Input> {
    public static final int MAX_INGREDIENTS = 4;

    /** What is in the pot, one item per entry. */
    public record Input(List<ItemStack> items) implements RecipeInput {
        @Override
        public ItemStack getItem(int index) {
            return items.get(index);
        }

        @Override
        public int size() {
            return items.size();
        }
    }

    @Override
    public boolean matches(Input input, Level level) {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack stack : input.items()) {
            if (!stack.isEmpty()) {
                items.add(stack);
            }
        }
        return items.size() == ingredients.size() && RecipeMatcher.findMatches(items, ingredients) != null;
    }

    /** True if the item is used by this recipe, so the pot accepts it. */
    public boolean uses(ItemStack stack) {
        for (Ingredient ingredient : ingredients) {
            if (ingredient.test(stack)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public ItemStack assemble(Input input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return ingredients;
    }

    /** No recipe book page for the pot. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.COOKING_POT_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipes.COOKING_POT.get();
    }

    public static final class Serializer implements RecipeSerializer<CookingPotRecipe> {
        private static final MapCodec<CookingPotRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.listOf().fieldOf("ingredients").flatXmap(list -> {
                    if (list.isEmpty() || list.size() > MAX_INGREDIENTS) {
                        return DataResult.<NonNullList<Ingredient>>error(() -> "A cooking pot recipe needs 1 to " + MAX_INGREDIENTS + " ingredients");
                    }
                    return DataResult.success(NonNullList.of(Ingredient.EMPTY, list.toArray(Ingredient[]::new)));
                }, DataResult::success).forGetter(CookingPotRecipe::ingredients),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(CookingPotRecipe::result),
                Codec.intRange(1, 72_000).optionalFieldOf("cooking_time", 200).forGetter(CookingPotRecipe::cookingTime),
                Codec.floatRange(0, 10_000).optionalFieldOf("xp", 60f).forGetter(CookingPotRecipe::xp)
        ).apply(instance, CookingPotRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, CookingPotRecipe> STREAM_CODEC = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list())
                        .map(list -> NonNullList.of(Ingredient.EMPTY, list.toArray(Ingredient[]::new)), List::copyOf),
                CookingPotRecipe::ingredients,
                ItemStack.STREAM_CODEC, CookingPotRecipe::result,
                ByteBufCodecs.VAR_INT, CookingPotRecipe::cookingTime,
                ByteBufCodecs.FLOAT, CookingPotRecipe::xp,
                CookingPotRecipe::new);

        @Override
        public MapCodec<CookingPotRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, CookingPotRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
