package dev.bobquest.town;

import dev.bobquest.Bobquest;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;

/**
 * What every claimed town gets from level 1: no hostile mobs spawn by themselves inside the
 * border; mobs can't change blocks there (endermen, door-breaking zombies, ravagers, creeper and
 * ghast blasts, withers); explosions not set off by a player break nothing; nothing tramples
 * farmland; fire goes out instead of spreading ({@code mixin/FireBlockMixin}). Level 2 makes
 * crops grow faster. Players can still build and break anything: the towns belong to everyone.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class TownProtection {
    /** Extra chance each random tick that a crop in a level 2 town grows anyway. */
    static final float CROP_BONUS = 0.15f;

    private TownProtection() {
    }

    public static Town townAt(Level level, BlockPos pos) {
        return level instanceof ServerLevel server ? TownService.at(server, pos) : null;
    }

    public static boolean protectedAt(Level level, BlockPos pos) {
        return townAt(level, pos) != null;
    }

    /** Spawns that count as the world filling itself with monsters; spawners, eggs and commands still work. */
    public static boolean blockedSpawn(MobSpawnType type) {
        return type == MobSpawnType.NATURAL || type == MobSpawnType.CHUNK_GENERATION || type == MobSpawnType.PATROL
                || type == MobSpawnType.REINFORCEMENT || type == MobSpawnType.EVENT;
    }

    @SubscribeEvent
    static void onSpawnCheck(MobSpawnEvent.PositionCheck event) {
        if (event.getEntity().getType().getCategory() == MobCategory.MONSTER && blockedSpawn(event.getSpawnType())
                && event.getLevel() instanceof ServerLevel level
                && TownService.at(level, BlockPos.containing(event.getX(), event.getY(), event.getZ())) != null) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }

    @SubscribeEvent
    static void onMobGriefing(EntityMobGriefingEvent event) {
        Entity entity = event.getEntity();
        if (entity != null && !(entity instanceof Player) && protectedAt(entity.level(), entity.blockPosition())) {
            event.setCanGrief(false);
        }
    }

    @SubscribeEvent
    static void onMobDestroyBlock(LivingDestroyBlockEvent event) {
        if (!(event.getEntity() instanceof Player) && protectedAt(event.getEntity().level(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    /** Explosions from anything but a player (or their TNT) leave town blocks standing. */
    @SubscribeEvent
    static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getExplosion().getIndirectSourceEntity() instanceof Player) {
            return;
        }
        Level level = event.getLevel();
        event.getAffectedBlocks().removeIf(pos -> protectedAt(level, pos));
    }

    @SubscribeEvent
    static void onTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (event.getLevel() instanceof Level level && protectedAt(level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onCropGrow(CropGrowEvent.Pre event) {
        if (event.getResult() == CropGrowEvent.Pre.Result.DEFAULT && event.getLevel() instanceof ServerLevel level) {
            Town town = TownService.at(level, event.getPos());
            if (town != null && town.has(TownLevel.FAST_CROPS) && level.random.nextFloat() < CROP_BONUS) {
                event.setResult(CropGrowEvent.Pre.Result.GROW);
            }
        }
    }

    /** Called from the fire mixin: fire inside a town or on the castle grounds that isn't on a fire source (netherrack and the like) just goes out. */
    public static boolean fireGoesOut(ServerLevel level, BlockPos pos) {
        return (TownService.at(level, pos) != null || dev.bobquest.castle.Castle.at(level, pos) != null)
                && !level.getBlockState(pos.below()).isFireSource(level, pos.below(), net.minecraft.core.Direction.UP);
    }
}
