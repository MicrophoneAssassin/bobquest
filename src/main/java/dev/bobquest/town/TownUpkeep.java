package dev.bobquest.town;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.network.NicknamePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * What towns do once a second: tell players when they cross a border, heal them (level 3), give
 * Hero of the Village for better prices (level 5), show nicknames, and keep each town's iron
 * golems (two from level 3, four at level 5) topped up, one new golem every 30 seconds at most.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class TownUpkeep {
    static final int HEAL_EVERY_SECONDS = 4;
    static final float HEAL = 1.0f;
    static final int GOLEM_EVERY_TICKS = 30 * 20;
    static final String GOLEM_TAG = "bobquest.town_golem.";

    /** Which town each online player was in at the last check (absent: none). */
    private static final Map<UUID, Integer> inTown = new HashMap<>();

    private TownUpkeep() {
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 0) {
            return;
        }
        int second = server.getTickCount() / 20;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickPlayer(player, second);
        }
        refreshNicknames(server);
        for (Town town : Towns.get(server).all()) {
            keepGolems(server, town);
        }
    }

    static void tickPlayer(ServerPlayer player, int second) {
        Town town = player.isSpectator() ? null : TownService.at(player);
        Integer was = inTown.get(player.getUUID());
        Integer now = town == null ? null : town.id;
        if (!Objects.equals(was, now)) {
            if (now == null) {
                inTown.remove(player.getUUID());
                Town old = Towns.get(player.server).byId(was);
                if (old != null) {
                    player.displayClientMessage(Component.translatable("bobquest.town.leaving", old.name).withStyle(ChatFormatting.GRAY), true);
                }
            } else {
                inTown.put(player.getUUID(), now);
                player.displayClientMessage(Component.translatable("bobquest.town.entering",
                        Component.literal(town.name).withStyle(ChatFormatting.GOLD), town.level), true);
            }
        }
        if (town == null || !player.isAlive()) {
            return;
        }
        if (town.has(TownLevel.HEALING) && second % HEAL_EVERY_SECONDS == 0 && player.getHealth() < player.getMaxHealth()) {
            player.heal(HEAL);
        }
        if (town.has(TownLevel.TRADE_DISCOUNT)) {
            player.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 60, 0, true, false, true));
        }
    }

    /** Spawns a golem if the town has fewer than its level allows and the charter's area is loaded. Returns the golem or null. */
    public static IronGolem keepGolems(MinecraftServer server, Town town) {
        int wanted = town.tier().golems();
        ServerLevel level = server.getLevel(town.dimension);
        if (wanted == 0 || level == null || !level.isPositionEntityTicking(town.charter)) {
            return null;
        }
        List<IronGolem> golems = golems(level, town);
        for (IronGolem golem : golems) {
            golem.restrictTo(town.charter, town.radius());
        }
        long time = level.getGameTime();
        if (golems.size() >= wanted || (town.lastGolem != 0 && time - town.lastGolem < GOLEM_EVERY_TICKS)) {
            return null;
        }
        town.lastGolem = time;
        return spawnGolem(level, town);
    }

    static List<IronGolem> golems(ServerLevel level, Town town) {
        BlockPos c = town.charter;
        int r = town.radius() + 32;
        AABB box = new AABB(c.getX() - r, level.getMinBuildHeight(), c.getZ() - r, c.getX() + r, level.getMaxBuildHeight(), c.getZ() + r);
        return level.getEntitiesOfClass(IronGolem.class, box, g -> g.isAlive() && g.getTags().contains(GOLEM_TAG + town.id));
    }

    static IronGolem spawnGolem(ServerLevel level, Town town) {
        for (int attempt = 0; attempt < 10; attempt++) {
            int dx = level.random.nextInt(13) - 6;
            int dz = level.random.nextInt(13) - 6;
            BlockPos column = town.charter.offset(dx, 0, dz);
            BlockPos feet = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (Math.abs(feet.getY() - town.charter.getY()) > 8 || !level.getFluidState(feet.below()).isEmpty()) {
                continue;
            }
            IronGolem golem = EntityType.IRON_GOLEM.create(level);
            if (golem == null) {
                return null;
            }
            golem.moveTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, level.random.nextFloat() * 360f, 0f);
            if (!level.noCollision(golem)) {
                continue;
            }
            golem.setPlayerCreated(true);
            golem.addTag(GOLEM_TAG + town.id);
            golem.restrictTo(town.charter, town.radius());
            golem.finalizeSpawn(level, level.getCurrentDifficultyAt(feet), MobSpawnType.MOB_SUMMONED, null);
            level.addFreshEntity(golem);
            return golem;
        }
        return null;
    }

    /**
     * Works out the nickname each online player should show (the one given them by the town
     * they're standing in) and sends any change to everyone.
     */
    public static void refreshNicknames(MinecraftServer server) {
        Towns towns = Towns.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Town town = player.isSpectator() ? null : towns.at(player.level().dimension(), player.getX(), player.getZ());
            String nick = town == null ? null : town.nickname(player.getUUID());
            if (!Objects.equals(nick, Nicknames.SERVER.get(player.getUUID()))) {
                show(server, player, nick);
            }
        }
    }

    static void show(MinecraftServer server, ServerPlayer player, String nick) {
        if (nick == null) {
            Nicknames.SERVER.remove(player.getUUID());
        } else {
            Nicknames.SERVER.put(player.getUUID(), nick);
        }
        player.refreshDisplayName();
        player.refreshTabListName();
        NicknamePayload payload = new NicknamePayload(player.getUUID(), nick == null ? "" : nick);
        for (ServerPlayer to : server.getPlayerList().getPlayers()) {
            if (TownService.canSend(to)) {
                PacketDistributor.sendToPlayer(to, payload);
            }
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && TownService.canSend(player)) {
            Nicknames.SERVER.forEach((id, nick) -> PacketDistributor.sendToPlayer(player, new NicknamePayload(id, nick)));
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            inTown.remove(player.getUUID());
            if (Nicknames.SERVER.containsKey(player.getUUID())) {
                show(player.server, player, null);
            }
        }
    }
}
