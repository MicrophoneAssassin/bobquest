package dev.bobquest.dungeon;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.artifact.Artifact;
import dev.bobquest.artifact.ArtifactHunt;
import dev.bobquest.discovery.Place;
import dev.bobquest.gear.Unique;
import dev.bobquest.gear.UniqueDrops;
import dev.bobquest.history.History;
import dev.bobquest.journal.Travel;
import dev.bobquest.party.PartyService;
import dev.bobquest.refill.Refills;
import dev.bobquest.region.Regions;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The quick way out of a big dungeon. Where each player walks in is remembered; opening one of the
 * dungeon's main chests offers them, and party members in the same dungeon, the trip back there.
 * Each player chooses when to take it, as long as they're still in the dungeon.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class DungeonWarp {
    /** Seconds a player must have been outside before walking in counts as a new visit. */
    static final int NEW_VISIT_SECONDS = 30;
    /** A spot just outside is used as the way in if the player stood there this recently, and this close. */
    private static final int OUTSIDE_SPOT_TICKS = 200;
    private static final int OUTSIDE_SPOT_RANGE = 16;
    private static final int REFILL_CHECK_TICKS = 600;

    /**
     * The structures are YUNG's Better Dungeons'; ids not in the registry are skipped. Few of its
     * catacombs have the "middle" chest, so every chest counts there.
     */
    private static final Map<ResourceLocation, Kind> DUNGEONS = new HashMap<>(Map.of(
            yungs("zombie_dungeon"), new Kind(Set.of(yungs("zombie_dungeon/chests/special")),
                    List.of(Unique.LYCHGATE, Unique.VESPER, Unique.SEXTONS_SPADE)),
            yungs("spider_dungeon"), new Kind(Set.of(yungs("spider_dungeon/chests/egg_room")),
                    List.of(Unique.GOSSAMER, Unique.CANDLEJACK, Unique.QUIET_WORD)),
            yungs("skeleton_dungeon"), new Kind(Set.of(yungs("skeleton_dungeon/chests/middle"), yungs("skeleton_dungeon/chests/common")),
                    List.of(Unique.OSSUARY, Unique.NEAR_MISS, Unique.VESPER, Unique.UPHEAVAL))));

    /** The loot tables of a dungeon's chests that count, and the uniques likeliest there. */
    private record Kind(Set<ResourceLocation> chests, List<Unique> uniques) {
        /** For a chest opened before loot tables were remembered: the first by name, in the catacombs the common one. */
        ResourceLocation usualLoot() {
            return chests.stream().min(Comparator.comparing(ResourceLocation::toString)).orElseThrow();
        }
    }

    /** A dungeon in the world. */
    private record Dungeon(Place place, StructureStart start) {
    }

    private record Spot(ResourceKey<Level> dimension, BlockPos pos, long time) {
    }

    /** {@code loot}: the loot table the chest still had, or null if somebody had opened it before. */
    private record Click(Dungeon dungeon, BlockPos chest, ResourceLocation loot, long time) {
    }

    /** What's remembered about a player only while they're online. */
    private static final class Memory {
        int secondsOutside;
        Spot outside;
        Click click;
    }

    private static final Map<UUID, Memory> MEMORY = new HashMap<>();

    private DungeonWarp() {
    }

    private static ResourceLocation yungs(String path) {
        return ResourceLocation.fromNamespaceAndPath("betterdungeons", path);
    }

    /** Whether this kind of structure is one of the big dungeons, so opening a main chest clears it. */
    public static boolean isDungeon(ResourceLocation structure) {
        return DUNGEONS.containsKey(structure);
    }

    /** For GameTests: treats a structure as a dungeon, or stops when {@code chests} is null. */
    public static void attach(ResourceLocation structure, Set<ResourceLocation> chests) {
        if (chests == null) {
            DUNGEONS.remove(structure);
        } else {
            DUNGEONS.put(structure, new Kind(chests, List.of()));
        }
    }

    private static Memory memory(ServerPlayer player) {
        return MEMORY.computeIfAbsent(player.getUUID(), id -> new Memory());
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0 && player.isAlive() && !player.isSpectator()) {
            check(player);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        MEMORY.remove(event.getEntity().getUUID());
    }

    /** Once a second: notices the player walking into a dungeon and remembers the way in. */
    public static void check(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        if (DUNGEONS.keySet().stream().noneMatch(structures::containsKey)) {
            return;
        }
        Memory memory = memory(player);
        BlockPos pos = player.blockPosition();
        Dungeon dungeon = dungeonAt(level, pos);
        if (dungeon != null && DungeonData.get(player.server).site(dungeon.place) instanceof DungeonData.Site known) {
            known.restore(level);
        }
        if (dungeon == null || !level.structureManager().structureHasPieceAt(pos, dungeon.start)) {
            // Between the pieces, or above them, isn't inside yet, but isn't away from the dungeon either.
            if (dungeon == null) {
                memory.secondsOutside++;
            }
            BlockPos spot = safeSpot(level, pos, 1, 2);
            if (spot != null) {
                memory.outside = new Spot(level.dimension(), spot, level.getGameTime());
            }
            return;
        }
        DungeonData.Site site = DungeonData.get(player.server).orCreate(dungeon.place);
        if (site.entry(player.getUUID()) == null || memory.secondsOutside >= NEW_VISIT_SECONDS) {
            Spot outside = memory.outside;
            BlockPos spot = outside != null && outside.dimension == level.dimension() && level.getGameTime() - outside.time <= OUTSIDE_SPOT_TICKS
                    && outside.pos.closerThan(pos, OUTSIDE_SPOT_RANGE) ? outside.pos : safeSpot(level, pos, 1, 2);
            if (spot == null) {
                return; // Falling or swimming in: wait until they stand somewhere.
            }
            site.enter(player.getUUID(), spot);
        }
        memory.secondsOutside = 0;
    }

    /** The dungeon whose bounds hold this spot, or null. */
    private static Dungeon dungeonAt(ServerLevel level, BlockPos pos) {
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (ResourceLocation id : DUNGEONS.keySet()) {
            Structure structure = structures.get(id);
            if (structure == null) {
                continue;
            }
            for (StructureStart start : level.structureManager().startsForStructure(SectionPos.of(pos), structure)) {
                if (start.isValid() && start.getBoundingBox().isInside(pos)) {
                    return new Dungeon(new Place(level.dimension(), id, start.getChunkPos().toLong()), start);
                }
            }
        }
        return null;
    }

    // ---- Main chests ----

    /** Notes a click on a chest that counts. Its loot table is gone once it opens, so this looks first. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onClick(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()
                || !(player.level().getBlockEntity(event.getPos()) instanceof RandomizableContainer chest)) {
            return;
        }
        Dungeon dungeon = dungeonAt(player.serverLevel(), event.getPos());
        if (dungeon == null) {
            return;
        }
        DungeonData.Site site = DungeonData.get(player.server).site(dungeon.place);
        boolean unopened = chest.getLootTable() != null && DUNGEONS.get(dungeon.place.structure()).chests.contains(chest.getLootTable().location());
        if (unopened || site != null && site.isChest(event.getPos())) {
            memory(player).click = new Click(dungeon, event.getPos().immutable(), unopened ? chest.getLootTable().location() : null, player.level().getGameTime());
        }
    }

    /** The chest did open: offer the trip, and give the player their roll for a unique in this dungeon. */
    @SubscribeEvent
    static void onOpen(PlayerContainerEvent.Open event) {
        Memory memory = MEMORY.get(event.getEntity().getUUID());
        if (memory == null || memory.click == null || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Click click = memory.click;
        memory.click = null;
        if (click.time == player.level().getGameTime()) {
            DungeonData.Site site = DungeonData.get(player.server).orCreate(click.dungeon.place);
            boolean full = click.loot != null;
            DungeonData.Chest fresh = site.fresh(click.chest);
            if (full) {
                site.addChest(click.chest, click.loot, player.level().getBlockState(click.chest));
            } else if (fresh != null && player.level().getBlockEntity(click.chest) instanceof Container chest) {
                ResourceLocation loot = fresh.loot() != null ? fresh.loot() : DUNGEONS.get(click.dungeon.place.structure()).usualLoot();
                Refills.addLoot(chest, player, click.chest, ResourceKey.create(Registries.LOOT_TABLE, loot), ItemStack.EMPTY, 0);
                full = true;
            }
            site.filled(click.chest);
            offer(player, click.dungeon);
            if (site.rollUnique(player.getUUID())) {
                UniqueDrops.rollInDungeon(player, site.tries(), DUNGEONS.get(click.dungeon.place.structure()).uniques,
                        Regions.danger(player.serverLevel(), click.chest), player.getRandom());
            }
            // One search per dungeon for the whole server. It goes to whoever opened the chest.
            if (ArtifactHunt.search(player.serverLevel(), Artifact.GRAVEKEEPERS_LANTERN, click.dungeon.place)) {
                player.getInventory().placeItemBackInInventory(new ItemStack(Artifact.GRAVEKEEPERS_LANTERN.item()));
            }
            if (full) {
                History.clear(player.server, click.dungeon.place, PartyService.credited(player,
                        member -> click.dungeon.start.getBoundingBox().isInside(member.blockPosition())));
            }
        }
    }

    // ---- Refilling ----

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % REFILL_CHECK_TICKS == 0) {
            refill(event.getServer());
        }
    }

    /**
     * Refills every dungeon that has been cleared for long enough and has nobody in it. The chests get
     * their new loot when someone opens them; here only broken chests and spawners are put back.
     */
    public static void refill(MinecraftServer server) {
        DungeonData data = DungeonData.get(server);
        for (Place place : data.places()) {
            ServerLevel level = server.getLevel(place.dimension());
            if (level == null || !DUNGEONS.containsKey(place.structure())) {
                continue;
            }
            DungeonData.Site site = data.site(place);
            if (Refills.due(server, place)) {
                StructureStart start = Refills.structure(level, place);
                if (start != null && !Refills.blocked(level, start.getBoundingBox())) {
                    site.refill();
                    History.ready(server, place);
                }
            }
            site.restore(level);
        }
    }

    /** Remembers a spawner a player breaks in a dungeon, so that it can come back. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.getBlockEntity(event.getPos()) instanceof SpawnerBlockEntity spawner) {
            Dungeon dungeon = dungeonAt(level, event.getPos());
            if (dungeon != null) {
                DungeonData.get(level.getServer()).orCreate(dungeon.place)
                        .addSpawner(event.getPos(), event.getState(), spawner.saveWithoutMetadata(level.registryAccess()));
            }
        }
    }

    private static void offer(ServerPlayer opener, Dungeon dungeon) {
        List<ServerPlayer> players = new ArrayList<>(PartyService.near(opener, Double.MAX_VALUE));
        players.removeIf(member -> !dungeon.start.getBoundingBox().isInside(member.blockPosition()));
        players.add(opener);
        DungeonData.Site site = DungeonData.get(opener.server).orCreate(dungeon.place);
        for (ServerPlayer player : players) {
            if (site.entry(player.getUUID()) == null || !site.offer(player.getUUID())) {
                continue;
            }
            Component button = Component.translatable("bobquest.dungeon.return").withStyle(style -> style
                    .withColor(ChatFormatting.AQUA).withUnderlined(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bobquest leave"))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("bobquest.dungeon.return.hint"))));
            player.sendSystemMessage(Component.translatable("bobquest.dungeon.offer",
                    dungeon.place.name().copy().withStyle(ChatFormatting.GOLD), button));
            player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.MASTER, 1.0f, 1.0f);
        }
    }

    // ---- The trip ----

    /** Takes the player back to where they came in, if they've been offered it. Returns whether they went. */
    public static boolean leave(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Dungeon dungeon = player.isAlive() ? dungeonAt(level, player.blockPosition()) : null;
        DungeonData.Site site = dungeon == null ? null : DungeonData.get(player.server).site(dungeon.place);
        BlockPos entry = site == null ? null : site.entry(player.getUUID());
        if (dungeon == null) {
            return refuse(player, "bobquest.dungeon.not_inside");
        }
        if (entry == null || !site.offered(player.getUUID())) {
            return refuse(player, "bobquest.dungeon.not_offered");
        }
        // The spot was safe when they came in, but it may have been built on or flooded since.
        BlockPos spot = safeSpot(level, entry, 6, 4);
        if (spot == null) {
            return refuse(player, "bobquest.dungeon.blocked");
        }
        Travel.teleport(player, level, spot);
        return true;
    }

    private static boolean refuse(ServerPlayer player, String message) {
        player.displayClientMessage(Component.translatable(message).withStyle(ChatFormatting.RED), false);
        return false;
    }

    /** The closest spot with solid ground, room to stand, and nothing that hurts or drowns, or null. */
    static BlockPos safeSpot(ServerLevel level, BlockPos near, int range, int height) {
        return BlockPos.findClosestMatch(near, range, height, feet -> {
            BlockPos below = feet.below();
            BlockState ground = level.getBlockState(below);
            return ground.isFaceSturdy(level, below, Direction.UP) && !EntityType.PLAYER.isBlockDangerous(ground)
                    && clear(level, feet) && clear(level, feet.above());
        }).map(BlockPos::immutable).orElse(null);
    }

    private static boolean clear(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty() && !EntityType.PLAYER.isBlockDangerous(state);
    }
}
