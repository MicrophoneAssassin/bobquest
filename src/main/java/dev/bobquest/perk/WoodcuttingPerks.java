package dev.bobquest.perk;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillEvents;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;

/** Effects of the Woodcutting perk tree. */
public final class WoodcuttingPerks {
    static final double INSTINCT_SPEED = 1.15;
    static final double SHARP_AXE_SPEED = 1.25;
    static final double APPLE_CHANCE = 0.10;
    static final double STICK_CHANCE = 0.25;
    static final double DOUBLE_LOG_CHANCE = 0.20;
    static final int TIMBER_LIMIT = 64;
    static final int CLEAN_CUT_RADIUS = 2;
    static final int CLEAN_CUT_LIMIT = 250;
    static final float ARBORIST_EXHAUSTION = 3.0f;
    /** Arborist needs more than this much food, so it can't starve anyone. */
    static final int ARBORIST_MIN_FOOD = 6;

    private WoodcuttingPerks() {
    }

    static boolean isLog(BlockState state) {
        return state.is(BlockTags.LOGS);
    }

    static boolean isWild(BlockState state) {
        return state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT);
    }

    // ---- Break speed (both sides) ----

    static float breakSpeed(Player player, BlockState state, float speed) {
        if (PerkSupport.skillOf(state) == Skill.WOODCUTTING
                && SkillService.hasPerk(player, PerkList.WOODCUTTING_LUMBERJACKS_INSTINCT)) {
            speed *= (float) INSTINCT_SPEED;
        }
        if (player.getMainHandItem().is(ItemTags.AXES) && state.is(BlockTags.MINEABLE_WITH_AXE)
                && SkillService.hasPerk(player, PerkList.WOODCUTTING_SHARP_AXE)) {
            speed *= (float) SHARP_AXE_SPEED;
        }
        return speed;
    }

    // ---- Timber and Clean Cut ----

    /** Called from the break event for natural blocks broken by a player who earns XP. */
    public static void onNaturalBreak(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state) {
        if (PerkSupport.isChaining() || !isLog(state) || player.isShiftKeyDown()
                || !player.getMainHandItem().is(ItemTags.AXES)
                || !SkillService.hasPerk(player, PerkList.WOODCUTTING_TIMBER)) {
            return;
        }
        List<BlockPos> logs = findTree(level, pos);
        if (logs == null) {
            return;
        }
        Runnable after = null;
        if (SkillService.hasPerk(player, PerkList.WOODCUTTING_CLEAN_CUT)) {
            List<BlockPos> felled = new ArrayList<>(logs);
            felled.add(pos.immutable());
            after = () -> clearLeaves(player, level, felled);
        }
        PerkSupport.queueChain(player, logs, after);
    }

    /**
     * The logs above and beside the broken one, or null if this isn't a tree. A tree has wild
     * (not player-placed) leaves near its logs, so log walls and cabins are never felled.
     */
    static List<BlockPos> findTree(ServerLevel level, BlockPos origin) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(origin.immutable());
        queue.add(origin.immutable());
        boolean hasLeaves = false;
        while (!queue.isEmpty() && found.size() < TIMBER_LIMIT) {
            BlockPos current = queue.poll();
            for (BlockPos p : BlockPos.betweenClosed(current.offset(-1, -1, -1), current.offset(1, 1, 1))) {
                BlockPos next = p.immutable();
                if (next.getY() < origin.getY() || !seen.add(next)) {
                    continue;
                }
                BlockState state = level.getBlockState(next);
                if (!hasLeaves && isWild(state)) {
                    hasLeaves = true;
                }
                if (isLog(state) && !SkillEvents.isPlaced(level, next)) {
                    found.add(next);
                    queue.add(next);
                    if (found.size() >= TIMBER_LIMIT) {
                        break;
                    }
                }
            }
        }
        return hasLeaves ? found : null;
    }

    /** Breaks the wild leaves around the felled logs, with their normal drops. */
    static void clearLeaves(ServerPlayer player, ServerLevel level, List<BlockPos> logs) {
        Set<BlockPos> leaves = new HashSet<>();
        for (BlockPos log : logs) {
            for (BlockPos p : BlockPos.betweenClosed(log.offset(-CLEAN_CUT_RADIUS, -CLEAN_CUT_RADIUS, -CLEAN_CUT_RADIUS),
                    log.offset(CLEAN_CUT_RADIUS, CLEAN_CUT_RADIUS, CLEAN_CUT_RADIUS))) {
                if (leaves.size() >= CLEAN_CUT_LIMIT) {
                    break;
                }
                if (isWild(level.getBlockState(p))) {
                    leaves.add(p.immutable());
                }
            }
        }
        for (BlockPos p : leaves) {
            PerkSupport.markNatural(level, p);
            level.destroyBlock(p, true, player);
        }
    }

    // ---- Drops ----

    static void onDrops(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state, List<ItemEntity> drops) {
        RandomSource random = level.getRandom();
        if (isLog(state)) {
            if (SkillService.hasPerk(player, PerkList.WOODCUTTING_DOUBLE_LOGS) && PerkSupport.roll(random, DOUBLE_LOG_CHANCE)) {
                List<ItemEntity> copies = new ArrayList<>();
                for (ItemEntity drop : drops) {
                    copies.add(PerkSupport.dropAt(level, pos, drop.getItem().copy()));
                }
                drops.addAll(copies);
            }
            if (SkillService.hasPerk(player, PerkList.WOODCUTTING_REPLANTER)) {
                replant(level, pos, state);
            }
        } else if (isWild(state) && SkillService.hasPerk(player, PerkList.WOODCUTTING_FORAGER)) {
            if (PerkSupport.roll(random, APPLE_CHANCE)) {
                drops.add(PerkSupport.dropAt(level, pos, new ItemStack(Items.APPLE)));
            }
            if (PerkSupport.roll(random, STICK_CHANCE)) {
                drops.add(PerkSupport.dropAt(level, pos, new ItemStack(Items.STICK, 1 + random.nextInt(2))));
            }
        }
    }

    /** Plants a matching sapling where the bottom log of a tree stood. */
    static void replant(ServerLevel level, BlockPos pos, BlockState log) {
        if (!level.getBlockState(pos).isAir() || isLog(level.getBlockState(pos.below()))) {
            return;
        }
        saplingFor(log).map(Block::defaultBlockState)
                .filter(sapling -> sapling.canSurvive(level, pos))
                .ifPresent(sapling -> level.setBlockAndUpdate(pos, sapling));
    }

    /** oak_log becomes oak_sapling, mangrove_log a propagule, crimson_stem a fungus. */
    static Optional<Block> saplingFor(BlockState log) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(log.getBlock());
        String wood = id.getPath().replaceFirst("^stripped_", "").replaceFirst("_(log|wood|stem|hyphae)$", "");
        String[] candidates = {wood + "_sapling", wood + "_propagule", wood + "_fungus"};
        for (String candidate : candidates) {
            Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(id.withPath(candidate));
            if (block.isPresent()) {
                return block;
            }
        }
        return Optional.empty();
    }

    // ---- Arborist ----

    /**
     * Right-clicking a sapling with an empty hand grows it like bone meal, for some hunger.
     * Returns true if the click was used (on both sides, so the client swings too).
     */
    static boolean tryArborist(Player player, Level level, BlockPos pos, BlockState state) {
        if (!player.getMainHandItem().isEmpty() || !state.is(BlockTags.SAPLINGS)
                || !(state.getBlock() instanceof BonemealableBlock growable)
                || player.getFoodData().getFoodLevel() <= ARBORIST_MIN_FOOD
                || !SkillService.hasPerk(player, PerkList.WOODCUTTING_ARBORIST)
                || !growable.isValidBonemealTarget(level, pos, state)) {
            return false;
        }
        if (level instanceof ServerLevel server) {
            if (growable.isBonemealSuccess(server, server.getRandom(), pos, state)) {
                growable.performBonemeal(server, server.getRandom(), pos, state);
            }
            server.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, pos, 15);
            player.causeFoodExhaustion(ARBORIST_EXHAUSTION);
        }
        return true;
    }
}
