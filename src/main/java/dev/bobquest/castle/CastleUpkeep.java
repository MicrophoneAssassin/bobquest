package dev.bobquest.castle;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.network.CastleStatePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * What the castle does by itself: gets built in new worlds, hands new players the map, notices
 * who reaches it, sends squatters while a goal asks for kills, and posts two iron golems at the
 * restored gate.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class CastleUpkeep {
    static final String SQUATTER_TAG = "bobquest.castle_squatter";
    static final String GUARD_TAG = "bobquest.castle_guard";
    private static final int MAX_SQUATTERS = 6;
    private static final int SQUATTER_EVERY_SECONDS = 5;
    private static final int GUARD_EVERY_SECONDS = 30;
    /** Squatters don't turn up closer to a player than this. */
    private static final double SQUATTER_DISTANCE = 8;
    /** How far guards stray from the gate. */
    private static final int GUARD_RANGE = 20;

    /** Who was on the grounds at the last check. */
    private static final Set<UUID> inside = new HashSet<>();

    private CastleUpkeep() {
    }

    @SubscribeEvent
    static void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD
                && !(level.getServer() instanceof GameTestServer) && Config.CASTLE.get()) {
            Castle castle = Castle.get(level.getServer());
            castle.pending = true;
            castle.setDirty();
        }
    }

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        inside.clear();
        ServerLevel level = event.getServer().overworld();
        Castle castle = Castle.get(event.getServer());
        CastleService.addPedestals(level, castle);
        if (!castle.pending) {
            return;
        }
        castle.pending = false;
        castle.setDirty();
        if (!castle.exists() && !CastleService.buildNearSpawn(level, level.getRandom())) {
            Bobquest.LOGGER.warn("Found no site for the castle near spawn; an operator can place one with /bobquest castle place here");
        }
    }

    @SubscribeEvent
    static void onLogIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CastleService.giveMap(player);
            CastleService.send(player, CastleStatePayload.SYNC);
        }
    }

    @SubscribeEvent
    static void onLogOut(PlayerEvent.PlayerLoggedOutEvent event) {
        inside.remove(event.getEntity().getUUID());
    }

    /** Any monster a player kills on the grounds counts, not only squatters, and undead count anywhere. */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (event.getEntity() instanceof Enemy && Castle.at(event.getEntity().level(), event.getEntity().blockPosition()) != null) {
            CastleService.record(player.server, CastleGoal.Type.KILL, 1);
        }
        if (event.getEntity() instanceof Enemy && event.getEntity().getType().is(EntityTypeTags.UNDEAD)) {
            CastleService.record(player.server, CastleGoal.Type.UNDEAD, 1);
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 10) {
            return;
        }
        Castle castle = Castle.get(server);
        if (!castle.exists()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            check(player, castle);
        }
        ServerLevel level = server.overworld();
        int second = server.getTickCount() / 20;
        if (second % SQUATTER_EVERY_SECONDS == 0) {
            sendSquatter(level, castle);
        }
        if (second % GUARD_EVERY_SECONDS == 0) {
            postGuard(level, castle);
            relight(level, castle);
        }
    }

    /** Notices a player arriving at or leaving the castle. */
    public static void check(ServerPlayer player, Castle castle) {
        boolean in = !player.isSpectator() && castle.contains(player.level(), player.blockPosition());
        if (in) {
            boolean known = castle.found();
            CastleService.reached(player, castle);
            if (inside.add(player.getUUID()) && known) {
                player.displayClientMessage(Component.translatable("bobquest.castle.entering", CastleService.name()), true);
            }
        } else if (inside.remove(player.getUUID())) {
            player.displayClientMessage(Component.translatable("bobquest.castle.leaving", CastleService.name()).withStyle(ChatFormatting.GRAY), true);
        }
    }

    /** Whether some wing is at a stage that still needs kills. */
    static boolean wantsKills(Castle castle) {
        for (CastleWing wing : CastleWing.values()) {
            CastleWing.Stage stage = castle.workable(wing) ? castle.current(wing) : null;
            for (int i = 0; stage != null && i < stage.goals().size(); i++) {
                CastleGoal goal = stage.goals().get(i);
                if (goal.type() == CastleGoal.Type.KILL && castle.count(wing, i) < goal.count()) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Sends one squatter (a zombie or skeleton in a cap, so it stands the sun) if a kill goal is
     * open, a player is on the grounds and there are few enough. Returns it, or null.
     */
    public static Mob sendSquatter(ServerLevel level, Castle castle) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || !wantsKills(castle)
                || level.players().stream().noneMatch(p -> !p.isSpectator() && castle.contains(level, p.blockPosition()))
                || tagged(level, castle, Mob.class, SQUATTER_TAG).size() >= MAX_SQUATTERS) {
            return null;
        }
        RandomSource random = level.getRandom();
        for (int attempt = 0; attempt < 8; attempt++) {
            BlockPos at = castle.world(CastleBuilds.SQUATTER_SPOTS.get(random.nextInt(CastleBuilds.SQUATTER_SPOTS.size())));
            if (level.hasNearbyAlivePlayer(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, SQUATTER_DISTANCE)) {
                continue;
            }
            Mob mob = (random.nextInt(3) == 0 ? EntityType.SKELETON : EntityType.ZOMBIE).create(level);
            if (mob == null) {
                return null;
            }
            mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, random.nextFloat() * 360f, 0f);
            if (!level.noCollision(mob)) {
                continue;
            }
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
            mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            mob.setDropChance(EquipmentSlot.HEAD, 0f);
            mob.addTag(SQUATTER_TAG);
            level.addFreshEntity(mob);
            return mob;
        }
        return null;
    }

    /** Posts a golem at the restored gate if there are fewer than two. Returns it, or null. */
    public static IronGolem postGuard(ServerLevel level, Castle castle) {
        BlockPos gate = castle.world(CastleBuilds.GATE);
        if (!castle.restored(CastleWing.GATEHOUSE) || !level.isPositionEntityTicking(gate)) {
            return null;
        }
        List<IronGolem> guards = tagged(level, castle, IronGolem.class, GUARD_TAG);
        // Where a golem must stay isn't saved with it, so set it again each time.
        guards.forEach(g -> g.restrictTo(gate, GUARD_RANGE));
        if (guards.size() >= CastleBuilds.GUARD_POSTS.size()) {
            return null;
        }
        BlockPos post = castle.world(CastleBuilds.GUARD_POSTS.get(guards.size()));
        IronGolem golem = EntityType.IRON_GOLEM.create(level);
        if (golem == null) {
            return null;
        }
        golem.moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, castle.front().toYRot(), 0f);
        golem.finalizeSpawn(level, level.getCurrentDifficultyAt(post), MobSpawnType.MOB_SUMMONED, null);
        golem.setPlayerCreated(true);
        golem.addTag(GUARD_TAG);
        golem.restrictTo(gate, GUARD_RANGE);
        level.addFreshEntity(golem);
        return golem;
    }

    /** Lights the hearths again if something put them out, since nobody can do it by hand. */
    public static void relight(ServerLevel level, Castle castle) {
        for (BlockPos local : CastleRooms.HEARTHS) {
            BlockPos pos = castle.world(local);
            if (level.isLoaded(pos)) {
                BlockState state = level.getBlockState(pos);
                if (state.is(Blocks.CAMPFIRE) && !state.getValue(CampfireBlock.LIT)) {
                    level.setBlockAndUpdate(pos, state.setValue(CampfireBlock.LIT, true));
                }
            }
        }
    }

    /** After a stage change: squatters leave when no goal needs them, guards when the gate isn't restored. */
    static void tidy(ServerLevel level, Castle castle) {
        if (!wantsKills(castle)) {
            tagged(level, castle, Mob.class, SQUATTER_TAG).forEach(Mob::discard);
        }
        if (!castle.restored(CastleWing.GATEHOUSE)) {
            tagged(level, castle, IronGolem.class, GUARD_TAG).forEach(Mob::discard);
        }
    }

    public static <T extends Mob> List<T> tagged(ServerLevel level, Castle castle, Class<T> type, String tag) {
        AABB box = AABB.of(Castle.footprint(castle.gate, castle.front)).inflate(48);
        return level.getEntitiesOfClass(type, box, m -> m.isAlive() && m.getTags().contains(tag));
    }
}
