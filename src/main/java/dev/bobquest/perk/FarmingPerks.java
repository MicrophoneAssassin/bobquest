package dev.bobquest.perk;

import java.util.ArrayList;
import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Effects of the Farming perk tree. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class FarmingPerks {
    static final double FARMHAND_CHANCE = 0.10;
    static final double BOUNTIFUL_CHANCE = 0.30;
    static final double GOLDEN_CARROT_CHANCE = 0.03;
    static final double GOLDEN_APPLE_CHANCE = 0.02;
    static final double TWINS_CHANCE = 0.20;
    /** Vanilla makes parents wait 6000 ticks (5 minutes) to breed again; Animal Handler halves it. */
    static final int HANDLER_BREED_COOLDOWN = 3000;

    private FarmingPerks() {
    }

    /** A fully grown crop: wheat, carrots, potatoes, beetroot, nether wart or cocoa. */
    public static boolean isMatureCrop(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.isMaxAge(state);
        }
        if (state.getBlock() instanceof NetherWartBlock) {
            return state.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE;
        }
        if (state.getBlock() instanceof CocoaBlock) {
            return state.getValue(CocoaBlock.AGE) >= CocoaBlock.MAX_AGE;
        }
        return false;
    }

    /** The same crop, freshly planted. */
    static BlockState seedling(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.getStateForAge(0);
        }
        if (state.getBlock() instanceof NetherWartBlock) {
            return state.setValue(NetherWartBlock.AGE, 0);
        }
        return state.setValue(CocoaBlock.AGE, 0);
    }

    static boolean hoe(Player player) {
        return player.getMainHandItem().is(ItemTags.HOES);
    }

    // ---- Harvesting ----

    /** Called from the break event when a player who earns XP harvests a mature crop. */
    public static void onHarvest(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state) {
        if (PerkSupport.isChaining() || !hoe(player) || !SkillService.hasPerk(player, PerkList.FARMING_SCYTHE)) {
            return;
        }
        List<BlockPos> crops = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
            if (!p.equals(pos) && isMatureCrop(level.getBlockState(p))) {
                crops.add(p.immutable());
            }
        }
        PerkSupport.queueChain(player, crops, null);
    }

    /** Changes the drops of a harvested crop, a grown melon or pumpkin, or natural leaves. */
    static void onDrops(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state, List<ItemEntity> drops) {
        RandomSource random = level.getRandom();
        if (state.is(BlockTags.LEAVES)) {
            if (SkillService.hasPerk(player, PerkList.FARMING_GOLDEN_HARVEST)) {
                goldify(level, pos, drops, Items.APPLE, Items.GOLDEN_APPLE, GOLDEN_APPLE_CHANCE, random);
            }
            return;
        }
        boolean crop = isMatureCrop(state);
        if (!crop && PerkSupport.skillOf(state) != Skill.FARMING) {
            return;
        }
        if (crop && hoe(player) && SkillService.hasPerk(player, PerkList.FARMING_REPLANT)) {
            replant(level, pos, state, drops);
        }
        if (drops.isEmpty()) {
            return;
        }
        if (SkillService.hasPerk(player, PerkList.FARMING_FARMHAND) && PerkSupport.roll(random, FARMHAND_CHANCE)) {
            drops.add(PerkSupport.dropAt(level, pos, produce(state, drops).copyWithCount(1)));
        }
        if (SkillService.hasPerk(player, PerkList.FARMING_BOUNTIFUL_HARVEST) && PerkSupport.roll(random, BOUNTIFUL_CHANCE)) {
            List<ItemEntity> copies = new ArrayList<>();
            for (ItemEntity drop : drops) {
                copies.add(PerkSupport.dropAt(level, pos, drop.getItem().copy()));
            }
            drops.addAll(copies);
        }
        if (SkillService.hasPerk(player, PerkList.FARMING_GOLDEN_HARVEST)) {
            goldify(level, pos, drops, Items.CARROT, Items.GOLDEN_CARROT, GOLDEN_CARROT_CHANCE, random);
        }
    }

    /** The crop's main produce (wheat rather than seeds), or its first drop. */
    static ItemStack produce(BlockState state, List<ItemEntity> drops) {
        Item seed = state.getBlock().asItem();
        for (ItemEntity drop : drops) {
            if (!drop.getItem().is(seed)) {
                return drop.getItem();
            }
        }
        return drops.get(0).getItem();
    }

    /** Replant: uses one seed from the drops to plant the crop again. */
    static void replant(ServerLevel level, BlockPos pos, BlockState state, List<ItemEntity> drops) {
        BlockState young = seedling(state);
        if (!level.getBlockState(pos).isAir() || !young.canSurvive(level, pos)) {
            return;
        }
        Item seed = state.getBlock().asItem();
        for (ItemEntity drop : drops) {
            if (drop.getItem().is(seed)) {
                drop.getItem().shrink(1);
                if (drop.getItem().isEmpty()) {
                    drops.remove(drop);
                }
                level.setBlockAndUpdate(pos, young);
                return;
            }
        }
    }

    /** Turns one plain item into its golden version, now and then. */
    static void goldify(ServerLevel level, BlockPos pos, List<ItemEntity> drops, Item plain, Item golden,
            double chance, RandomSource random) {
        for (ItemEntity drop : drops) {
            if (drop.getItem().is(plain) && PerkSupport.roll(random, chance)) {
                drop.getItem().shrink(1);
                if (drop.getItem().isEmpty()) {
                    drops.remove(drop);
                }
                drops.add(PerkSupport.dropAt(level, pos, new ItemStack(golden)));
                return;
            }
        }
    }

    // ---- Animals ----

    @SubscribeEvent
    static void onBreed(BabyEntitySpawnEvent event) {
        if (!(event.getCausedByPlayer() instanceof ServerPlayer player) || event.getChild() == null
                || !(event.getParentA().level() instanceof ServerLevel level)) {
            return;
        }
        if (SkillService.hasPerk(player, PerkList.FARMING_ANIMAL_HANDLER)) {
            // Vanilla sets the wait after this event, so shorten it once the breeding is done.
            PerkSupport.later(() -> {
                shortenWait(event.getParentA());
                shortenWait(event.getParentB());
            });
        }
        if (SkillService.hasPerk(player, PerkList.FARMING_TWINS) && PerkSupport.roll(level.getRandom(), TWINS_CHANCE)
                && event.getParentA() instanceof Animal mother && event.getParentB() instanceof Animal father) {
            PerkSupport.later(() -> twin(level, mother, father));
        }
    }

    static void shortenWait(Entity parent) {
        if (parent instanceof AgeableMob mob && mob.getAge() > HANDLER_BREED_COOLDOWN) {
            mob.setAge(HANDLER_BREED_COOLDOWN);
        }
    }

    static void twin(ServerLevel level, Animal mother, Animal father) {
        if (!mother.isAlive() || !father.isAlive()) {
            return;
        }
        AgeableMob baby = mother.getBreedOffspring(level, father);
        if (baby == null) {
            return;
        }
        baby.setBaby(true);
        baby.moveTo(mother.getX(), mother.getY(), mother.getZ(), 0.0f, 0.0f);
        baby.finalizeSpawn(level, level.getCurrentDifficultyAt(mother.blockPosition()), MobSpawnType.BREEDING, null);
        level.addFreshEntityWithPassengers(baby);
    }

    /** Rancher: animals a player kills drop one more meat or leather. */
    @SubscribeEvent
    static void onAnimalDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Animal animal) || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || !SkillService.hasPerk(player, PerkList.FARMING_RANCHER)) {
            return;
        }
        for (ItemEntity drop : event.getDrops()) {
            ItemStack stack = drop.getItem();
            if (stack.has(DataComponents.FOOD) || stack.is(Items.LEATHER) || stack.is(Items.RABBIT_HIDE)) {
                event.getDrops().add(PerkSupport.dropAt((ServerLevel) animal.level(), animal.blockPosition(), stack.copyWithCount(1)));
                return;
            }
        }
    }

    /** Master Farmer: no trampling farmland, on foot or riding. */
    @SubscribeEvent
    static void onTrample(BlockEvent.FarmlandTrampleEvent event) {
        Entity entity = event.getEntity();
        Entity rider = entity.getControllingPassenger();
        Player player = entity instanceof Player p ? p : rider instanceof Player p ? p : null;
        if (player != null && SkillService.hasPerk(player, PerkList.FARMING_MASTER_FARMER)) {
            event.setCanceled(true);
        }
    }
}
