package dev.bobquest.cooking;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import dev.bobquest.perk.PerkList;
import dev.bobquest.registry.ModBlocks;
import dev.bobquest.registry.ModRecipes;
import dev.bobquest.skill.SkillEvents;
import dev.bobquest.skill.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Holds up to four ingredients and the finished meal. While the ingredients match a recipe and
 * there is heat below, it cooks. The cook is the last player who added an ingredient: they get
 * the Cooking XP, and their Sous Chef perk speeds the pot up.
 */
public class CookingPotBlockEntity extends BlockEntity {
    /** Blocks under the pot that heat it. Campfires only count while lit. */
    public static final TagKey<Block> HEAT_SOURCES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("bobquest", "heat_sources"));
    /** Meals made per batch. */
    public static final int SERVINGS = 2;
    static final int SOUS_CHEF_SPEED = 2;

    private final List<ItemStack> ingredients = new ArrayList<>();
    private ItemStack meal = ItemStack.EMPTY;
    private int progress;
    private UUID cook;

    public CookingPotBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.COOKING_POT_ENTITY.get(), pos, state);
    }

    // ---- Player interaction ----

    /** True if some pot recipe uses this item. Checked on both sides, so it ignores what is in the pot. */
    public boolean accepts(ItemStack stack) {
        if (stack.isEmpty() || level == null) {
            return false;
        }
        for (RecipeHolder<CookingPotRecipe> recipe : level.getRecipeManager().getAllRecipesFor(ModRecipes.COOKING_POT.get())) {
            if (recipe.value().uses(stack)) {
                return true;
            }
        }
        return false;
    }

    /** Adds one of the stack. With a meal waiting, hands the meal over instead. Returns false if nothing happened. */
    public boolean add(ServerPlayer player, ItemStack stack) {
        if (!meal.isEmpty()) {
            takeMeal(player);
            return true;
        }
        if (ingredients.size() >= CookingPotRecipe.MAX_INGREDIENTS) {
            player.displayClientMessage(Component.translatable("bobquest.pot.full").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        ingredients.add(stack.copyWithCount(1));
        if (!player.hasInfiniteMaterials()) {
            // A honey bottle leaves its glass bottle behind.
            ItemStack leftover = stack.getCraftingRemainingItem();
            stack.shrink(1);
            if (!leftover.isEmpty()) {
                give(player, leftover);
            }
        }
        cook = player.getUUID();
        progress = 0;
        level.playSound(null, worldPosition, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4f, 1.2f);
        changed();
        if (findRecipe().isPresent() && !heated()) {
            player.displayClientMessage(Component.translatable("bobquest.pot.needs_heat").withStyle(ChatFormatting.GRAY), true);
        }
        return true;
    }

    /** Empty hand: take the meal; sneaking, take back the last ingredient; otherwise say what is inside. */
    public void use(ServerPlayer player) {
        if (!meal.isEmpty()) {
            takeMeal(player);
        } else if (player.isShiftKeyDown() && !ingredients.isEmpty()) {
            give(player, ingredients.remove(ingredients.size() - 1));
            progress = 0;
            changed();
        } else {
            player.displayClientMessage(status(), true);
        }
    }

    private void takeMeal(ServerPlayer player) {
        give(player, meal);
        meal = ItemStack.EMPTY;
        level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.5f, 1.0f);
        changed();
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    private Component status() {
        if (ingredients.isEmpty()) {
            return Component.translatable("bobquest.pot.empty").withStyle(ChatFormatting.GRAY);
        }
        MutableComponent list = Component.empty();
        for (int i = 0; i < ingredients.size(); i++) {
            if (i > 0) {
                list.append(", ");
            }
            list.append(ingredients.get(i).getHoverName());
        }
        String key = findRecipe().isEmpty() ? "bobquest.pot.no_recipe" : heated() ? "bobquest.pot.cooking" : "bobquest.pot.needs_heat_with";
        return Component.translatable(key, list).withStyle(ChatFormatting.GRAY);
    }

    // ---- Cooking ----

    public static void serverTick(Level level, BlockPos pos, BlockState state, CookingPotBlockEntity pot) {
        pot.tick((ServerLevel) level);
    }

    private void tick(ServerLevel level) {
        if (!meal.isEmpty() || ingredients.isEmpty() || !heated()) {
            return;
        }
        Optional<RecipeHolder<CookingPotRecipe>> recipe = findRecipe();
        if (recipe.isEmpty()) {
            return;
        }
        ServerPlayer cookPlayer = cook == null ? null : level.getServer().getPlayerList().getPlayer(cook);
        progress += cookPlayer != null && SkillService.hasPerk(cookPlayer, PerkList.COOKING_SOUS_CHEF) ? SOUS_CHEF_SPEED : 1;
        if (level.getGameTime() % 10 == 0) {
            level.sendParticles(ParticleTypes.BUBBLE_POP, worldPosition.getX() + 0.5, worldPosition.getY() + 0.65,
                    worldPosition.getZ() + 0.5, 2, 0.2, 0.0, 0.2, 0.0);
        }
        if (progress < recipe.get().value().cookingTime()) {
            setChanged();
            return;
        }
        CookingPotRecipe done = recipe.get().value();
        ItemStack result = done.assemble(new CookingPotRecipe.Input(ingredients), level.registryAccess());
        meal = result.copyWithCount(result.getCount() * SERVINGS);
        ingredients.clear();
        progress = 0;
        level.playSound(null, worldPosition, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.6f, 1.4f);
        changed();
        if (cookPlayer != null) {
            SkillEvents.onPotCooked(cookPlayer, done, meal);
        }
    }

    public Optional<RecipeHolder<CookingPotRecipe>> findRecipe() {
        if (level == null || ingredients.isEmpty()) {
            return Optional.empty();
        }
        return level.getRecipeManager().getRecipeFor(ModRecipes.COOKING_POT.get(), new CookingPotRecipe.Input(ingredients), level);
    }

    public boolean heated() {
        BlockState below = level.getBlockState(worldPosition.below());
        return below.is(HEAT_SOURCES) && (!below.hasProperty(BlockStateProperties.LIT) || below.getValue(BlockStateProperties.LIT));
    }

    public List<ItemStack> ingredients() {
        return List.copyOf(ingredients);
    }

    public ItemStack meal() {
        return meal;
    }

    void dropContents() {
        for (ItemStack stack : ingredients) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
        }
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), meal);
        ingredients.clear();
        meal = ItemStack.EMPTY;
    }

    /** Saves, and shows the pot's stage in its block state. */
    private void changed() {
        setChanged();
        int stage = !meal.isEmpty() ? 2 : ingredients.isEmpty() ? 0 : 1;
        BlockState state = getBlockState();
        if (state.getValue(CookingPotBlock.STAGE) != stage) {
            level.setBlock(worldPosition, state.setValue(CookingPotBlock.STAGE, stage), Block.UPDATE_ALL);
        }
    }

    // ---- Saving ----

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (ItemStack stack : ingredients) {
            list.add(stack.save(registries));
        }
        tag.put("ingredients", list);
        if (!meal.isEmpty()) {
            tag.put("meal", meal.save(registries));
        }
        tag.putInt("progress", progress);
        if (cook != null) {
            tag.putUUID("cook", cook);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ingredients.clear();
        for (Tag entry : tag.getList("ingredients", Tag.TAG_COMPOUND)) {
            ItemStack.parse(registries, entry).ifPresent(ingredients::add);
        }
        meal = tag.contains("meal") ? ItemStack.parse(registries, tag.getCompound("meal")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        progress = tag.getInt("progress");
        cook = tag.hasUUID("cook") ? tag.getUUID("cook") : null;
    }
}
