package dev.bobquest.townspeople;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

import dev.bobquest.Bobquest;
import dev.bobquest.registry.ModBlocks;
import dev.bobquest.town.Town;
import dev.bobquest.town.TownService;
import dev.bobquest.town.Towns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * People who move into claimed towns as they level up. The town saves who they are and where they
 * stand ({@link Townsperson}); the entity only stands in for them, so one that goes missing is put
 * back, and one whose town is gone is taken away.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class Townspeople {
    /** On every townsperson's entity. */
    public static final String TAG = "bobquest.townsperson";
    private static final int CHECK_EVERY_TICKS = 5 * 20;
    /** How far they may be pushed before they're put back. */
    private static final double MAX_STRAY = 2.0;
    private static final List<String> NAMES = List.of("Marta", "Osric", "Hilda", "Bram", "Tilly", "Edmund", "Greta", "Wilf",
            "Nell", "Godwin", "Ada", "Rolf", "Maud", "Piers", "Ivy", "Tobin");

    public record Resident(Town town, Townsperson person) {
    }

    private Townspeople() {
    }

    private static boolean available() {
        return ModList.get().isLoaded("easy_npc");
    }

    /** Called once while the mod loads. */
    public static void setUp() {
        if (available()) {
            EasyNpcBridge.register();
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_EVERY_TICKS == 0) {
            for (Town town : Towns.get(server).all()) {
                keep(server, town);
            }
        }
    }

    /** Lets in whoever the town's level brings, and puts back anyone missing or out of place. */
    public static void keep(MinecraftServer server, Town town) {
        ServerLevel level = server.getLevel(town.dimension());
        if (!available() || level == null) {
            return;
        }
        for (TownJob job : TownJob.values()) {
            Townsperson person = town.person(job);
            if (person != null) {
                putBack(level, town, person);
            } else if (town.has(job.townLevel()) && isReady(level, town.charter())) {
                moveIn(level, town, job);
            }
        }
    }

    private static void moveIn(ServerLevel level, Town town, TownJob job) {
        BlockPos home = findHome(level, town);
        if (home == null) {
            return;
        }
        Townsperson person = new Townsperson(UUID.randomUUID(), job, NAMES.get(level.random.nextInt(NAMES.size())), home);
        town.putPerson(person);
        Towns.get(level.getServer()).setDirty();
        if (spawn(level, person) != null) {
            level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("bobquest.townsperson.moved_in",
                    person.title(), Component.literal(town.name()).withStyle(ChatFormatting.GOLD)), false);
        }
    }

    private static void putBack(ServerLevel level, Town town, Townsperson person) {
        if (!isReady(level, person.home())) {
            return;
        }
        Entity entity = level.getEntity(person.id());
        if (entity != null && entity.distanceToSqr(Vec3.atBottomCenterOf(person.home())) <= MAX_STRAY * MAX_STRAY) {
            return;
        }
        if (!canStand(level, person.home())) {
            BlockPos home = findHome(level, town);
            if (home == null) {
                return;
            }
            person = person.withHome(home);
            town.putPerson(person);
            Towns.get(level.getServer()).setDirty();
        }
        if (entity == null) {
            spawn(level, person);
        } else {
            Vec3 spot = Vec3.atBottomCenterOf(person.home());
            entity.teleportTo(spot.x, spot.y, spot.z);
        }
    }

    /** Whether a spot's entities are loaded, so one that isn't there is really missing. */
    private static boolean isReady(ServerLevel level, BlockPos pos) {
        return level.isPositionEntityTicking(pos) && level.areEntitiesLoaded(ChunkPos.asLong(pos));
    }

    private static Entity spawn(ServerLevel level, Townsperson person) {
        Entity entity = EasyNpcBridge.spawn(level, person.job().preset(), Vec3.atBottomCenterOf(person.home()), person.id());
        if (entity == null) {
            Bobquest.LOGGER.error("Could not bring {} ({}) into the world", person.name(), person.job());
            return null;
        }
        entity.addTag(TAG);
        entity.setCustomName(person.title());
        entity.setCustomNameVisible(true);
        return entity;
    }

    /** The town is gone, and so are its people. Anyone not loaded now is taken away in {@link #onJoin}. */
    public static void leave(ServerLevel level, Town town) {
        if (available()) {
            for (Townsperson person : town.people()) {
                if (level.getEntity(person.id()) != null) {
                    EasyNpcBridge.remove(level, person.id());
                }
            }
        }
    }

    /** Who a townsperson's entity stands in for, or null. */
    public static Resident byId(MinecraftServer server, UUID id) {
        for (Town town : Towns.get(server).all()) {
            for (Townsperson person : town.people()) {
                if (person.id().equals(id)) {
                    return new Resident(town, person);
                }
            }
        }
        return null;
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity().getTags().contains(TAG)
                && byId(level.getServer(), event.getEntity().getUUID()) == null) {
            event.setCanceled(true);
        }
    }

    /** Nobody drives off with the innkeeper. */
    @SubscribeEvent
    static void onMount(EntityMountEvent event) {
        if (event.isMounting() && event.getEntityMounting().getTags().contains(TAG)) {
            event.setCanceled(true);
        }
    }

    /** The innkeeper works by the bounty board; putting up another one in the town moves them there. */
    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getLevel() instanceof ServerLevel level
                && event.getPlacedBlock().is(ModBlocks.BOUNTY_BOARD.get())) {
            Town town = TownService.at(level, event.getPos());
            Townsperson person = town == null ? null : town.person(TownJob.INNKEEPER);
            BlockPos home = person == null ? null : spotBy(level, event.getPos());
            if (home != null) {
                town.putPerson(person.withHome(home));
                Towns.get(level.getServer()).setDirty();
                keep(level.getServer(), town);
                player.displayClientMessage(Component.translatable("bobquest.townsperson.works_here", person.title()), true);
            }
        }
    }

    /** By the bounty board nearest the charter, or else by the charter itself. Null if there's no room. */
    private static BlockPos findHome(ServerLevel level, Town town) {
        BlockPos charter = town.charter();
        return boards(level, town).sorted(Comparator.comparingDouble(charter::distSqr))
                .map(board -> spotBy(level, board)).filter(Objects::nonNull).findFirst()
                .orElseGet(() -> BlockPos.betweenClosedStream(charter.offset(-4, -2, -4), charter.offset(4, 2, 4))
                        .map(BlockPos::immutable)
                        .filter(pos -> pos.distSqr(charter) >= 4 && canStand(level, pos))
                        .min(Comparator.comparingDouble(charter::distSqr)).orElse(null));
    }

    /** Bounty boards in the loaded part of the town. Most chunk sections are ruled out by their palette alone. */
    private static Stream<BlockPos> boards(ServerLevel level, Town town) {
        Stream.Builder<BlockPos> found = Stream.builder();
        ChunkPos.rangeClosed(new ChunkPos(town.charter()), (town.radius() >> 4) + 1).forEach(at -> {
            LevelChunk chunk = level.getChunkSource().getChunkNow(at.x, at.z);
            if (chunk == null) {
                return;
            }
            for (int i = 0; i < chunk.getSectionsCount(); i++) {
                LevelChunkSection section = chunk.getSection(i);
                if (section.hasOnlyAir() || !section.maybeHas(state -> state.is(ModBlocks.BOUNTY_BOARD.get()))) {
                    continue;
                }
                BlockPos corner = new BlockPos(at.getMinBlockX(), chunk.getSectionYFromSectionIndex(i) << 4, at.getMinBlockZ());
                for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(15, 15, 15))) {
                    if (chunk.getBlockState(pos).is(ModBlocks.BOUNTY_BOARD.get()) && town.contains(level.dimension(), pos)) {
                        found.add(pos.immutable());
                    }
                }
            }
        });
        return found.build();
    }

    /** Room to stand beside a board, not straight in front of it, where players use it. Null if there is none. */
    private static BlockPos spotBy(ServerLevel level, BlockPos board) {
        BlockState state = level.getBlockState(board);
        if (!state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            return null;
        }
        Direction front = state.getValue(HorizontalDirectionalBlock.FACING);
        for (int side : new int[] {1, -1, 2, -2}) {
            for (int out = 0; out <= 1; out++) {
                for (int down = 0; down <= 2; down++) {
                    BlockPos pos = board.relative(front, out).relative(front.getClockWise(), side).below(down);
                    if (canStand(level, pos)) {
                        return pos;
                    }
                }
            }
        }
        return null;
    }

    private static boolean canStand(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && isFree(level, pos) && isFree(level, pos.above());
    }

    private static boolean isFree(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty();
    }
}
