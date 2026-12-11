package dev.bobquest.alchemy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.bobquest.Bobquest;
import dev.bobquest.registry.ModPotions;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.brewing.IBrewingRecipe;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;

/**
 * Ingredient alchemy in the vanilla brewing stand.
 *
 * <ul>
 * <li>Water bottle + an ingredient: a potion of that ingredient's effect.</li>
 * <li>That potion + an ingredient with a different effect: a potion with both effects.</li>
 * <li>Redstone makes it last longer, glowstone makes it stronger (one of the two, once).</li>
 * <li>Gunpowder and dragon's breath turn it into splash and lingering potions.</li>
 * </ul>
 *
 * <p>An ingredient potion remembers how it was made (its ingredients and upgrade), and every
 * brewing step rebuilds it from that recipe. So perk changes made when a potion is taken out
 * never carry into the next step. Vanilla ingredients and vanilla potions brew as before.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class AlchemyBrewing implements IBrewingRecipe {
    public static final double EXTEND_FACTOR = 8.0 / 3.0;
    public static final double AMPLIFY_DURATION_FACTOR = 0.5;
    public static final int MAX_EFFECTS = 2;

    /** Custom data key holding an ingredient potion's recipe. */
    static final String RECIPE_KEY = "bobquest_brew";
    /** Custom data key set once a potion has given Alchemy XP and perks, so it can't again. */
    static final String CREDITED_KEY = "bobquest_brewed";
    /** Custom data key on a vanilla potion that perks changed: the potion it was. */
    static final String VANILLA_KEY = "bobquest_from";

    public enum Upgrade {
        NONE, EXTENDED, AMPLIFIED
    }

    public record Recipe(List<ResourceLocation> ingredients, Upgrade upgrade) {
        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            ListTag list = new ListTag();
            for (ResourceLocation id : ingredients) {
                list.add(StringTag.valueOf(id.toString()));
            }
            tag.put("ingredients", list);
            tag.putString("upgrade", upgrade.name());
            return tag;
        }

        static Recipe fromTag(CompoundTag tag) {
            List<ResourceLocation> ingredients = new ArrayList<>();
            for (Tag entry : tag.getList("ingredients", Tag.TAG_STRING)) {
                ResourceLocation id = ResourceLocation.tryParse(entry.getAsString());
                if (id != null) {
                    ingredients.add(id);
                }
            }
            Upgrade upgrade;
            try {
                upgrade = Upgrade.valueOf(tag.getString("upgrade"));
            } catch (IllegalArgumentException e) {
                upgrade = Upgrade.NONE;
            }
            return new Recipe(List.copyOf(ingredients), upgrade);
        }

        Recipe with(ResourceLocation ingredient) {
            List<ResourceLocation> more = new ArrayList<>(ingredients);
            more.add(ingredient);
            return new Recipe(List.copyOf(more), upgrade);
        }

        Recipe upgraded(Upgrade to) {
            return new Recipe(ingredients, to);
        }
    }

    @SubscribeEvent
    static void onRegisterBrewing(RegisterBrewingRecipesEvent event) {
        event.getBuilder().addRecipe(new AlchemyBrewing());
    }

    // ---- IBrewingRecipe ----

    @Override
    public boolean isInput(ItemStack input) {
        return isPotionItem(input);
    }

    @Override
    public boolean isIngredient(ItemStack ingredient) {
        return IngredientEffect.of(ingredient) != null || ingredient.is(Items.REDSTONE) || ingredient.is(Items.GLOWSTONE_DUST)
                || ingredient.is(Items.GUNPOWDER) || ingredient.is(Items.DRAGON_BREATH);
    }

    @Override
    public ItemStack getOutput(ItemStack input, ItemStack ingredient) {
        if (!isPotionItem(input)) {
            return ItemStack.EMPTY;
        }
        Item form = input.getItem();
        Recipe recipe = recipeOf(input);
        IngredientEffect added = IngredientEffect.of(ingredient);
        if (added != null) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(ingredient.getItem());
            if (isPlainWater(input)) {
                return build(form, new Recipe(List.of(id), Upgrade.NONE));
            }
            if (recipe != null && recipe.upgrade() == Upgrade.NONE && recipe.ingredients().size() < MAX_EFFECTS
                    && !hasEffect(recipe, added)) {
                return build(form, recipe.with(id));
            }
            return ItemStack.EMPTY;
        }
        // Changing the bottle keeps a perk-changed vanilla potion's finished effects.
        Item newForm = ingredient.is(Items.GUNPOWDER) && form == Items.POTION ? Items.SPLASH_POTION
                : ingredient.is(Items.DRAGON_BREATH) && form == Items.SPLASH_POTION ? Items.LINGERING_POTION
                : null;
        if (recipe == null) {
            Holder<Potion> vanilla = vanillaOrigin(input);
            if (vanilla != null && newForm != null) {
                ItemStack out = input.transmuteCopy(newForm, 1);
                out.set(DataComponents.CUSTOM_NAME, vanillaName(newForm, vanilla));
                return out;
            }
            return ItemStack.EMPTY;
        }
        if (newForm != null) {
            return build(newForm, recipe);
        }
        if (recipe.upgrade() == Upgrade.NONE) {
            if (ingredient.is(Items.REDSTONE) && hasLastingEffect(recipe)) {
                return build(form, recipe.upgraded(Upgrade.EXTENDED));
            }
            if (ingredient.is(Items.GLOWSTONE_DUST)) {
                return build(form, recipe.upgraded(Upgrade.AMPLIFIED));
            }
        }
        return ItemStack.EMPTY;
    }

    // ---- Making and reading ingredient potions ----

    static boolean isPotionItem(ItemStack stack) {
        return stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION);
    }

    static boolean isPlainWater(ItemStack stack) {
        PotionContents contents = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        return contents.is(Potions.WATER) && contents.customEffects().isEmpty();
    }

    public static boolean isBrew(ItemStack stack) {
        return isBrew(stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY));
    }

    /** PotionContents.is only matches potions without custom effects, so this checks the base potion itself. */
    static boolean isBrew(PotionContents contents) {
        return contents.potion().isPresent() && contents.potion().get().is(ModPotions.BREW.getKey());
    }

    /** The recipe of an ingredient potion, or null for anything else. */
    public static Recipe recipeOf(ItemStack stack) {
        if (!isBrew(stack)) {
            return null;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(RECIPE_KEY)) {
            return null;
        }
        Recipe recipe = Recipe.fromTag(data.copyTag().getCompound(RECIPE_KEY));
        return recipe.ingredients().isEmpty() ? null : recipe;
    }

    private static boolean hasEffect(Recipe recipe, IngredientEffect effect) {
        for (ResourceLocation id : recipe.ingredients()) {
            IngredientEffect other = IngredientEffect.of(BuiltInRegistries.ITEM.get(id));
            if (other != null && other.effect().equals(effect.effect())) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasLastingEffect(Recipe recipe) {
        for (ResourceLocation id : recipe.ingredients()) {
            IngredientEffect effect = IngredientEffect.of(BuiltInRegistries.ITEM.get(id));
            if (effect != null && !effect.effect().value().isInstantenous()) {
                return true;
            }
        }
        return false;
    }

    /** Makes an ingredient potion, or returns empty if an ingredient is no longer one. */
    public static ItemStack build(Item form, Recipe recipe) {
        List<MobEffectInstance> effects = new ArrayList<>();
        for (ResourceLocation id : recipe.ingredients()) {
            IngredientEffect effect = IngredientEffect.of(BuiltInRegistries.ITEM.get(id));
            if (effect == null) {
                return ItemStack.EMPTY;
            }
            effects.add(effect.potionEffect(recipe.upgrade()));
        }
        ItemStack stack = new ItemStack(form);
        stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.of(ModPotions.BREW), Optional.empty(), effects));
        stack.set(DataComponents.CUSTOM_NAME, brewName(form, effects));
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(RECIPE_KEY, recipe.toTag()));
        return stack;
    }

    /** "Potion of Speed", "Splash Potion of Speed and Haste". Not italic, unlike a renamed item. */
    static Component brewName(Item form, List<MobEffectInstance> effects) {
        Component names = effects.get(0).getEffect().value().getDisplayName();
        if (effects.size() > 1) {
            names = Component.translatable("bobquest.potion.and", names, effects.get(1).getEffect().value().getDisplayName());
        }
        String key = form == Items.SPLASH_POTION ? "splash" : form == Items.LINGERING_POTION ? "lingering" : "drink";
        return Component.translatable("bobquest.potion." + key, names).withStyle(style -> style.withItalic(false));
    }

    static Component vanillaName(Item form, Holder<Potion> potion) {
        return Component.translatable(Potion.getName(Optional.of(potion), form.getDescriptionId() + ".effect."))
                .withStyle(style -> style.withItalic(false));
    }

    /** The vanilla potion a perk-changed potion started as, or null. */
    static Holder<Potion> vanillaOrigin(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(VANILLA_KEY)) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(data.copyTag().getString(VANILLA_KEY));
        return id == null ? null : BuiltInRegistries.POTION.getHolder(id).orElse(null);
    }

    /**
     * Gives a potion new effects. An ingredient potion keeps its recipe. A vanilla potion becomes
     * a plain bottle of those effects that keeps its name and color, and remembers what it was.
     */
    public static void setEffects(ItemStack stack, List<MobEffectInstance> effects) {
        PotionContents contents = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        if (isBrew(contents)) {
            stack.set(DataComponents.POTION_CONTENTS, new PotionContents(contents.potion(), contents.customColor(), List.copyOf(effects)));
            return;
        }
        Optional<Holder<Potion>> vanilla = contents.potion();
        stack.set(DataComponents.POTION_CONTENTS,
                new PotionContents(Optional.empty(), Optional.of(contents.getColor()), List.copyOf(effects)));
        if (vanilla.isPresent()) {
            if (!stack.has(DataComponents.CUSTOM_NAME)) {
                stack.set(DataComponents.CUSTOM_NAME, vanillaName(stack.getItem(), vanilla.get()));
            }
            vanilla.get().unwrapKey().ifPresent(key ->
                    CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(VANILLA_KEY, key.location().toString())));
        }
    }

    // ---- Taking potions out of the stand ----

    public static boolean isCredited(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains(CREDITED_KEY);
    }

    public static void markCredited(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(CREDITED_KEY, true));
    }

    /**
     * The real stack a player just took from a brewing stand. A click hands over the stack
     * itself, but shift-click hands the event a copy, after the real one is already in the
     * player's inventory.
     */
    public static ItemStack takenStack(Player player, ItemStack fromEvent) {
        if (player.containerMenu.getCarried() == fromEvent) {
            return fromEvent;
        }
        List<ItemStack> inventory = player.getInventory().items;
        for (ItemStack stack : inventory) {
            if (stack == fromEvent) {
                return fromEvent;
            }
        }
        for (ItemStack stack : inventory) {
            if (!isCredited(stack) && ItemStack.matches(stack, fromEvent)) {
                return stack;
            }
        }
        return fromEvent;
    }

    /** Effect ids of a potion, sorted: the "kind" used for first-brew bonuses. */
    public static String kind(PotionContents contents) {
        List<String> ids = new ArrayList<>();
        contents.forEachEffect(effect -> effect.getEffect().unwrapKey().ifPresent(key -> ids.add(key.location().toString())));
        ids.sort(String::compareTo);
        return String.join("+", ids);
    }
}
