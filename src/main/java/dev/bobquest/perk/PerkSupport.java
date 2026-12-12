package dev.bobquest.perk;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import dev.bobquest.registry.ModDataMaps;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillXp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.state.BlockState;

/** Shared helpers for perk effects. */
public final class PerkSupport {
    /** Blocks broken this tick that were natural (not placed by a player or made by fluids). */
    private static final Set<GlobalPos> NATURAL_BREAKS = new HashSet<>();

    /** Extra blocks to break at the end of the tick (vein miner, wide dig, timber). */
    private static final List<Chain> PENDING_CHAINS = new ArrayList<>();

    /** Small jobs to run at the end of the tick, after the event that queued them has finished. */
    private static final List<Runnable> LATER = new ArrayList<>();

    /** True while a chain is breaking blocks, so those breaks don't start more chains. */
    private static boolean chaining;

    /** Tests can force every perk chance to succeed (true) or fail (false). Null means random. */
    public static Boolean forcedRolls = null;

    private PerkSupport() {
    }

    private record Chain(ServerPlayer player, ItemStack tool, List<BlockPos> positions, Runnable after) {
    }

    // ---- Natural breaks: decided when the block breaks, read when its drops are made ----

    public static void markNatural(ServerLevel level, BlockPos pos) {
        NATURAL_BREAKS.add(GlobalPos.of(level.dimension(), pos.immutable()));
    }

    public static boolean consumeNatural(ServerLevel level, BlockPos pos) {
        return NATURAL_BREAKS.remove(GlobalPos.of(level.dimension(), pos));
    }

    // ---- Chain breaking ----

    public static boolean isChaining() {
        return chaining;
    }

    /**
     * Breaks the positions at the end of this tick, as the player with the tool they hold now.
     * Waiting lets the block that started the chain finish breaking first, with its own drops.
     * Each chained block goes through the normal break path: XP, drops and tool wear all apply.
     */
    public static void queueChain(ServerPlayer player, List<BlockPos> positions, Runnable after) {
        if (!positions.isEmpty() || after != null) {
            PENDING_CHAINS.add(new Chain(player, player.getMainHandItem(), positions, after));
        }
    }

    public static void later(Runnable job) {
        LATER.add(job);
    }

    /** Runs queued jobs and chains, then forgets this tick's natural breaks. Called at the end of each server tick. */
    public static void endOfTick() {
        while (!LATER.isEmpty()) {
            List<Runnable> jobs = new ArrayList<>(LATER);
            LATER.clear();
            jobs.forEach(Runnable::run);
        }
        while (!PENDING_CHAINS.isEmpty()) {
            List<Chain> chains = new ArrayList<>(PENDING_CHAINS);
            PENDING_CHAINS.clear();
            for (Chain chain : chains) {
                run(chain);
            }
        }
        NATURAL_BREAKS.clear();
    }

    private static void run(Chain chain) {
        ServerPlayer player = chain.player();
        if (player.isRemoved()) {
            return;
        }
        chaining = true;
        try {
            for (BlockPos pos : chain.positions()) {
                if (player.getMainHandItem() != chain.tool() || nearlyBroken(chain.tool())) {
                    break;
                }
                player.gameMode.destroyBlock(pos);
            }
            if (chain.after() != null) {
                chain.after().run();
            }
        } finally {
            chaining = false;
        }
    }

    /** Chains stop one use before a tool would break, so perks never destroy a tool. */
    private static boolean nearlyBroken(ItemStack tool) {
        return tool.isDamageableItem() && tool.getDamageValue() >= tool.getMaxDamage() - 1;
    }

    // ---- Block helpers ----

    /** The skill a block gives XP to, or null. */
    public static Skill skillOf(BlockState state) {
        SkillXp xp = state.getBlockHolder().getData(ModDataMaps.BLOCK_XP);
        return xp == null ? null : xp.skill();
    }

    /** The eight blocks around one, in the flat 3x3 square that faces the way the player looks. */
    public static List<BlockPos> squareAround(ServerPlayer player, BlockPos origin) {
        Direction.Axis axis = Direction.orderedByNearest(player)[0].getAxis();
        List<BlockPos> square = new ArrayList<>();
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                if (a != 0 || b != 0) {
                    square.add(switch (axis) {
                        case X -> origin.offset(0, a, b);
                        case Y -> origin.offset(a, 0, b);
                        case Z -> origin.offset(a, b, 0);
                    });
                }
            }
        }
        return square;
    }

    // ---- Attribute bonuses that last while a condition holds ----

    /** Adds the modifier while wanted is true and removes it otherwise. Cheap to call every tick. */
    public static void keepModifier(LivingEntity entity, Holder<Attribute> attribute, ResourceLocation id,
            double amount, AttributeModifier.Operation operation, boolean wanted) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        if (wanted && !instance.hasModifier(id)) {
            instance.addTransientModifier(new AttributeModifier(id, amount, operation));
        } else if (!wanted && instance.hasModifier(id)) {
            instance.removeModifier(id);
        }
    }

    // ---- Chances and drops ----

    public static boolean roll(RandomSource random, double chance) {
        if (forcedRolls != null) {
            return forcedRolls;
        }
        return random.nextDouble() < chance;
    }

    /** What the item smelts into, or empty if it doesn't smelt. Keeps the stack's count. */
    public static Optional<ItemStack> smelted(ServerLevel level, ItemStack stack) {
        SingleRecipeInput input = new SingleRecipeInput(stack);
        Optional<RecipeHolder<SmeltingRecipe>> recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level);
        return recipe.map(r -> r.value().assemble(input, level.registryAccess()))
                .filter(result -> !result.isEmpty())
                .map(result -> result.copyWithCount(result.getCount() * stack.getCount()));
    }

    public static ItemEntity dropAt(ServerLevel level, BlockPos pos, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
        item.setDefaultPickUpDelay();
        return item;
    }
}
