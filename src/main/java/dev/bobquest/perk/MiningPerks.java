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
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/** Effects of the Mining perk tree. */
public final class MiningPerks {
    static final double INSTINCT_SPEED = 1.10;
    static final double EXCAVATOR_SPEED = 1.25;
    static final int PROSPECT_RADIUS = 8;
    static final double DOUBLE_ORE_CHANCE = 0.20;
    static final int VEIN_LIMIT = 24;
    static final double GEM_CHANCE = 0.01;
    static final double SMELT_CHANCE = 0.25;
    static final int SPELUNKER_INTERVAL = 40;
    static final int SPELUNKER_DURATION = 300;

    private MiningPerks() {
    }

    static boolean isOre(BlockState state) {
        return state.is(Tags.Blocks.ORES);
    }

    static boolean isMiningBlock(BlockState state) {
        return PerkSupport.skillOf(state) == Skill.MINING;
    }

    // ---- Break speed (both sides) ----

    static float breakSpeed(Player player, BlockState state, float speed) {
        if (isMiningBlock(state) && SkillService.hasPerk(player, PerkList.MINING_MINERS_INSTINCT)) {
            speed *= (float) INSTINCT_SPEED;
        }
        if (player.getMainHandItem().is(ItemTags.PICKAXES) && state.is(BlockTags.MINEABLE_WITH_PICKAXE)
                && SkillService.hasPerk(player, PerkList.MINING_EXCAVATOR)) {
            speed *= (float) EXCAVATOR_SPEED;
        }
        return speed;
    }

    // ---- When a natural block breaks ----

    /** Called from the break event for natural blocks broken by a player who earns XP. */
    public static void onNaturalBreak(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state) {
        if (PerkSupport.isChaining() || !player.hasCorrectToolForDrops(state)) {
            return;
        }
        if (isOre(state)) {
            if (SkillService.hasPerk(player, PerkList.MINING_PROSPECTOR)) {
                prospect(player, level, pos);
            }
            if (player.isShiftKeyDown() && SkillService.hasPerk(player, PerkList.MINING_VEIN_MINER)) {
                PerkSupport.queueChain(player, findVein(level, pos, state), null);
            }
        } else if (isMiningBlock(state) && player.isShiftKeyDown()
                && player.getMainHandItem().is(ItemTags.PICKAXES)
                && SkillService.hasPerk(player, PerkList.MINING_WIDE_DIG)) {
            PerkSupport.queueChain(player, findWideDig(player, level, pos, state), null);
        }
    }

    /** Sparks fly from the broken ore toward the nearest other ore. Only the miner sees them. */
    static void prospect(ServerPlayer player, ServerLevel level, BlockPos origin) {
        BlockPos nearest = null;
        double best = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.withinManhattan(origin, PROSPECT_RADIUS, PROSPECT_RADIUS, PROSPECT_RADIUS)) {
            if (p.equals(origin)) {
                continue;
            }
            double dist = p.distSqr(origin);
            if (dist < best && dist <= PROSPECT_RADIUS * PROSPECT_RADIUS && isOre(level.getBlockState(p))) {
                best = dist;
                nearest = p.immutable();
            }
        }
        if (nearest == null) {
            return;
        }
        double dx = nearest.getX() - origin.getX();
        double dy = nearest.getY() - origin.getY();
        double dz = nearest.getZ() - origin.getZ();
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        for (int i = 0; i < 6; i++) {
            // Count 0 makes the offsets a velocity, so each spark travels toward the ore.
            level.sendParticles(player, ParticleTypes.END_ROD, true,
                    origin.getX() + 0.5, origin.getY() + 0.5, origin.getZ() + 0.5, 0,
                    dx / length, dy / length, dz / length, 0.08 + i * 0.04);
        }
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6f, 1.4f);
    }

    /** Touching blocks of the same ore, nearest first, up to the vein limit. Placed blocks are skipped. */
    static List<BlockPos> findVein(ServerLevel level, BlockPos origin, BlockState state) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(origin);
        queue.add(origin);
        while (!queue.isEmpty() && found.size() < VEIN_LIMIT) {
            BlockPos current = queue.poll();
            for (BlockPos p : BlockPos.betweenClosed(current.offset(-1, -1, -1), current.offset(1, 1, 1))) {
                BlockPos next = p.immutable();
                if (!seen.add(next)) {
                    continue;
                }
                if (level.getBlockState(next).is(state.getBlock()) && !SkillEvents.isPlaced(level, next)) {
                    found.add(next);
                    queue.add(next);
                    if (found.size() >= VEIN_LIMIT) {
                        break;
                    }
                }
            }
        }
        return found;
    }

    /**
     * The 3x3 square around the block, facing the way the player looks. Only natural mining blocks
     * that are no harder than the one broken, so a dig through stone won't take obsidian with it.
     */
    static List<BlockPos> findWideDig(ServerPlayer player, ServerLevel level, BlockPos origin, BlockState state) {
        Direction facing = Direction.orderedByNearest(player)[0];
        Direction.Axis axis = facing.getAxis();
        float hardness = state.getDestroySpeed(level, origin);
        List<BlockPos> found = new ArrayList<>();
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                if (a == 0 && b == 0) {
                    continue;
                }
                BlockPos p = switch (axis) {
                    case X -> origin.offset(0, a, b);
                    case Y -> origin.offset(a, 0, b);
                    case Z -> origin.offset(a, b, 0);
                };
                BlockState other = level.getBlockState(p);
                if (isMiningBlock(other) && !isOre(other) && !SkillEvents.isPlaced(level, p)
                        && other.getDestroySpeed(level, p) <= hardness && player.hasCorrectToolForDrops(other)) {
                    found.add(p);
                }
            }
        }
        return found;
    }

    // ---- Drops ----

    /** Changes the drops of a natural mining block broken by this player. */
    static void onDrops(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state, List<ItemEntity> drops) {
        if (!isMiningBlock(state) || !player.hasCorrectToolForDrops(state)) {
            return;
        }
        RandomSource random = level.getRandom();
        if (isOre(state)) {
            // Silk Touch drops the ore block itself: leave that alone so it can't be doubled twice.
            boolean silk = drops.stream().anyMatch(d -> d.getItem().is(state.getBlock().asItem()));
            if (silk || drops.isEmpty()) {
                return;
            }
            if (SkillService.hasPerk(player, PerkList.MINING_HEART_OF_THE_MOUNTAIN)) {
                for (ItemEntity drop : drops) {
                    if (PerkSupport.roll(random, SMELT_CHANCE)) {
                        smelted(level, drop.getItem()).ifPresent(drop::setItem);
                    }
                }
            }
            if (SkillService.hasPerk(player, PerkList.MINING_DOUBLE_ORE) && PerkSupport.roll(random, DOUBLE_ORE_CHANCE)) {
                List<ItemEntity> copies = new ArrayList<>();
                for (ItemEntity drop : drops) {
                    copies.add(PerkSupport.dropAt(level, pos, drop.getItem().copy()));
                }
                drops.addAll(copies);
            }
        } else if (SkillService.hasPerk(player, PerkList.MINING_GEM_FINDER) && PerkSupport.roll(random, GEM_CHANCE)) {
            drops.add(PerkSupport.dropAt(level, pos, randomGem(random)));
        }
    }

    static Optional<ItemStack> smelted(ServerLevel level, ItemStack stack) {
        SingleRecipeInput input = new SingleRecipeInput(stack);
        Optional<RecipeHolder<SmeltingRecipe>> recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level);
        return recipe.map(r -> r.value().assemble(input, level.registryAccess()))
                .filter(result -> !result.isEmpty())
                .map(result -> result.copyWithCount(result.getCount() * stack.getCount()));
    }

    /** Lapis 40%, amethyst 30%, emerald 15%, diamond 15%. */
    static ItemStack randomGem(RandomSource random) {
        int roll = random.nextInt(100);
        if (roll < 40) {
            return new ItemStack(Items.LAPIS_LAZULI, 1 + random.nextInt(3));
        }
        if (roll < 70) {
            return new ItemStack(Items.AMETHYST_SHARD);
        }
        if (roll < 85) {
            return new ItemStack(Items.EMERALD);
        }
        return new ItemStack(Items.DIAMOND);
    }

    // ---- Spelunker ----

    /** Night vision underground, checked every two seconds. */
    static void tickSpelunker(ServerPlayer player) {
        if (player.tickCount % SPELUNKER_INTERVAL != 0 || !SkillService.hasPerk(player, PerkList.MINING_SPELUNKER)) {
            return;
        }
        BlockPos pos = player.blockPosition();
        if (pos.getY() < player.level().getSeaLevel() && !player.level().canSeeSky(pos)) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, SPELUNKER_DURATION, 0, true, false, true));
        }
    }
}
