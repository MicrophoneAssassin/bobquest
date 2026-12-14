package dev.bobquest.encounter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.ToIntFunction;

import dev.bobquest.Bobquest;
import dev.bobquest.artifact.Artifact;
import dev.bobquest.artifact.ArtifactHunt;
import dev.bobquest.discovery.Place;
import dev.bobquest.gear.UniqueDrops;
import dev.bobquest.encounter.EncounterData.Site;
import dev.bobquest.encounter.EncounterData.Status;
import dev.bobquest.encounter.SpotFinder.Spot;
import dev.bobquest.history.BobquestEvent;
import dev.bobquest.history.History;
import dev.bobquest.journal.Journal;
import dev.bobquest.party.PartyService;
import dev.bobquest.refill.Refills;
import dev.bobquest.region.Regions;
import dev.bobquest.registry.ModBlocks;
import dev.bobquest.structure.gen.GeneratedBuildingPiece;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Guarded places. Once a second each player's surroundings are checked for structures an
 * {@link Encounter} guards. The first time one is near and fully loaded, guards, a named leader and a
 * sealed stash are put in spots {@link SpotFinder} finds. When the leader dies the stash opens, with a
 * separate share of loot for every player. Some time later (see {@link Refills}) the guards are back and
 * the stash is sealed again.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class EncounterService {
    private static final int CHECK_EVERY_TICKS = 20;
    /** Structures within this many chunks of a player are set up. */
    private static final int CHUNK_RANGE = 3;
    /** Added to guards' health and damage per danger level above 1 (see {@link Regions#danger}). */
    public static final double HEALTH_PER_STEP = 0.35;
    public static final double DAMAGE_PER_STEP = 0.2;
    private static final int GUARD_LEASH = 14;
    private static final int LEADER_LEASH = 8;
    /** Players this close to the stash see the place's name when it's cleared, and party members get credit. */
    private static final int CLEARED_RANGE = 64;

    /** How long to wait after a refill found no room. */
    private static final int RETRY_TICKS = 1200;

    private static final String GUARD_TAG = Bobquest.MODID + ":guard";
    private static final ResourceLocation HEALTH_ID = Bobquest.id("encounter_health");

    private EncounterService() {
    }

    // ---- Finding and setting up places ----

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % CHECK_EVERY_TICKS == 10 && !player.isSpectator()) {
            check(player);
        }
    }

    /** Sets up or refreshes every guarded place near the player. */
    public static void check(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (Encounters.all().isEmpty()) {
            return;
        }
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        EncounterData data = EncounterData.get(level.getServer());
        for (int dx = -CHUNK_RANGE; dx <= CHUNK_RANGE; dx++) {
            for (int dz = -CHUNK_RANGE; dz <= CHUNK_RANGE; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(player.chunkPosition().x + dx, player.chunkPosition().z + dz);
                if (chunk == null) {
                    continue;
                }
                // Looking up a start can load its chunk, so walk over a copy.
                for (var entry : List.copyOf(chunk.getAllReferences().entrySet())) {
                    ResourceLocation id = structures.getKey(entry.getKey());
                    ResourceLocation encounter = id == null ? null : Encounters.guarding(id);
                    if (encounter == null) {
                        continue;
                    }
                    for (long startChunk : entry.getValue().toLongArray()) {
                        Place place = new Place(level.dimension(), id, startChunk);
                        Site site = data.site(place);
                        if (site != null) {
                            if (site.status != Status.CLEARED || !Refills.due(level.getServer(), place) || !refill(level, site)) {
                                refresh(level, site);
                            }
                        } else {
                            setUp(level, place, encounter, entry.getKey());
                        }
                    }
                }
            }
        }
    }

    private static void setUp(ServerLevel level, Place place, ResourceLocation encounter, Structure structure) {
        List<StructureStart> starts = new ArrayList<>();
        level.structureManager().fillStartsForStructure(structure, LongSet.of(place.startChunk()), starts::add);
        if (!starts.isEmpty()) {
            List<StructurePiece> pieces = starts.getFirst().getPieces();
            BlockPos stash = pieces.stream().map(p -> p instanceof GeneratedBuildingPiece building ? building.stashSpot() : null)
                    .filter(Objects::nonNull).findFirst().orElse(null);
            setUp(level, place, encounter, pieces.stream().map(StructurePiece::getBoundingBox).toList(),
                    spot -> Regions.danger(level, spot), stash);
        }
    }

    /** For GameTests: sets a place up as if its stash stood where the danger is this high. */
    public static Site setUp(ServerLevel level, Place place, ResourceLocation id, Collection<BoundingBox> pieces, int danger) {
        return setUp(level, place, id, pieces, spot -> danger, null);
    }

    /**
     * Puts an encounter's guards, leader and stash in a structure made of these boxes. The stash goes to
     * {@code stashSpot} if that isn't null and can be reached. The danger at the stash counts for the whole
     * place, since a place can lie across a region's border. Returns null when it must be tried again
     * later: on peaceful, or while part of the structure isn't loaded.
     */
    private static Site setUp(ServerLevel level, Place place, ResourceLocation id, Collection<BoundingBox> pieces,
            ToIntFunction<BlockPos> dangerAt, BlockPos stashSpot) {
        Encounter encounter = Encounters.get(id);
        if (encounter == null || pieces.isEmpty() || level.getDifficulty() == Difficulty.PEACEFUL || !loaded(level, pieces)) {
            return null;
        }
        EncounterData data = EncounterData.get(level.getServer());
        RandomSource random = level.getRandom();
        Placement placement = place(level, new SpotFinder(level, pieces), encounter.leader().type(), stashSpot);
        if (placement == null) {
            Bobquest.LOGGER.info("No room for {} at {}", id, place);
            return data.add(place, id, Status.SKIPPED);
        }
        Site site = data.add(place, id, Status.GUARDED);
        History.ready(level.getServer(), place);
        site.stash = placement.stash();
        site.leaderPos = placement.leader();
        site.leaderName = encounter.leaderNames().get(random.nextInt(encounter.leaderNames().size()));
        level.setBlockAndUpdate(site.stash, ModBlocks.STASH.get().defaultBlockState()
                .setValue(StashBlock.FACING, facing(placement, site.stash)));
        int danger = dangerAt.applyAsInt(site.stash);
        spawnLeader(level, site, encounter, danger);
        spawnGuards(level, site, encounter, placement.spots(), danger, encounter.guardCount(danger, random));
        return site;
    }

    private static void spawnGuards(ServerLevel level, Site site, Encounter encounter, List<Spot> spots, int danger, int count) {
        List<BlockPos> taken = new ArrayList<>(List.of(site.leaderPos, site.stash));
        for (int i = 0; i < count; i++) {
            Encounter.Fighter guard = encounter.pickGuard(level.getRandom());
            BlockPos pos = guardSpot(level, spots, taken, guard.type());
            if (pos != null && spawn(level, guard, pos, danger, GUARD_LEASH, null) != null) {
                taken.add(pos);
            }
        }
    }

    /**
     * Brings a cleared place's leader and missing guards back and seals its stash, which stays where it
     * is. What players left in their shares stays too. Returns whether it happened; if not, a later check
     * tries again.
     */
    private static boolean refill(ServerLevel level, Site site) {
        Encounter encounter = Encounters.get(site.encounter);
        if (encounter == null || level.getGameTime() < site.retryAt || level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        StructureStart start = Refills.structure(level, site.place);
        if (start == null) {
            return false;
        }
        // Not the start's own bounds: those are 12 blocks wider for structures that shape the ground.
        List<BoundingBox> pieces = start.getPieces().stream().map(StructurePiece::getBoundingBox).toList();
        BoundingBox bounds = BoundingBox.encapsulatingBoxes(pieces).orElseThrow();
        if (Refills.blocked(level, bounds) || !loaded(level, pieces) || !level.isLoaded(site.stash)
                || bounds.intersectingChunks().anyMatch(chunk -> !level.areEntitiesLoaded(chunk.toLong()))) {
            return false;
        }
        List<Spot> spots = new SpotFinder(level, pieces).find(site.stash);
        BlockPos leaderPos = leaderSpot(level, spots, encounter.leader().type(), site.stash);
        BlockState stash = level.getBlockState(site.stash);
        if (leaderPos == null || !stash.is(ModBlocks.STASH.get()) && !stash.canBeReplaced()) {
            site.retryAt = level.getGameTime() + RETRY_TICKS;
            return false;
        }
        site.status = Status.GUARDED;
        site.leaderPos = leaderPos;
        site.leaderName = encounter.leaderNames().get(level.getRandom().nextInt(encounter.leaderNames().size()));
        site.tries.next();
        History.ready(level.getServer(), site.place);
        level.setBlockAndUpdate(site.stash, (stash.is(ModBlocks.STASH.get()) ? stash : ModBlocks.STASH.get().defaultBlockState())
                .setValue(StashBlock.LOCKED, true));
        int danger = Regions.danger(level, site.stash);
        // Guards nobody killed last time are still at their posts.
        BoundingBox posts = bounds.inflatedBy(SpotFinder.MARGIN);
        int left = level.getEntitiesOfClass(Mob.class, AABB.of(bounds).inflate(2 * GUARD_LEASH), mob -> mob.isAlive() && isGuard(mob)
                && NbtUtils.readBlockPos(mob.getPersistentData().getCompound(GUARD_TAG), "home").filter(posts::isInside).isPresent()).size();
        spawnLeader(level, site, encounter, danger);
        spawnGuards(level, site, encounter, spots, danger, encounter.guardCount(danger, level.getRandom()) - left);
        Journal.syncAll(level.getServer());
        return true;
    }

    private static boolean loaded(ServerLevel level, Collection<BoundingBox> pieces) {
        for (BoundingBox box : pieces) {
            for (int x = (box.minX() - SpotFinder.MARGIN) >> 4; x <= (box.maxX() + SpotFinder.MARGIN) >> 4; x++) {
                for (int z = (box.minZ() - SpotFinder.MARGIN) >> 4; z <= (box.maxZ() + SpotFinder.MARGIN) >> 4; z++) {
                    if (level.getChunkSource().getChunkNow(x, z) == null) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Where the stash and the leader go, and every spot still reachable with the stash in place. */
    private record Placement(BlockPos stash, BlockPos leader, List<Spot> spots) {
    }

    /**
     * The stash goes to the wanted spot, or else deep inside, under a roof and against a wall if possible,
     * where it blocks nobody's way; the leader beside it.
     */
    private static Placement place(ServerLevel level, SpotFinder finder, EntityType<?> leader, BlockPos wanted) {
        List<Spot> all = finder.find(null);
        List<Spot> candidates = all.stream().filter(Spot::inside)
                .sorted(Comparator.comparingInt((Spot s) -> s.pos().equals(wanted) ? Integer.MAX_VALUE : stashScore(level, s)).reversed()).limit(8).toList();
        Placement best = null;
        for (Spot stash : candidates) {
            List<Spot> left = finder.find(stash.pos());
            BlockPos leaderPos = leaderSpot(level, left, leader, stash.pos());
            if (leaderPos != null && (best == null || left.size() > best.spots().size())) {
                best = new Placement(stash.pos(), leaderPos, left);
                if (left.size() >= all.size() * 0.95) {
                    break;
                }
            }
        }
        return best;
    }

    /** The best free spot beside the stash, or null if there's none near it. */
    private static BlockPos leaderSpot(ServerLevel level, List<Spot> spots, EntityType<?> leader, BlockPos stash) {
        return spots.stream().map(Spot::pos)
                .filter(p -> p.distSqr(stash) >= 2 && fits(level, leader, p))
                .min(Comparator.comparingDouble(p -> p.distSqr(stash) + 8 * Mth.square(p.getY() - stash.getY())))
                .filter(p -> p.distSqr(stash) <= 100).orElse(null);
    }

    private static int stashScore(ServerLevel level, Spot spot) {
        int walls = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos wall = spot.pos().relative(side);
            if (level.getBlockState(wall).isFaceSturdy(level, wall, side.getOpposite())) {
                walls++;
            }
        }
        // In the open, a long way in may only mean it is on top of something, like a tent.
        boolean roofed = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spot.pos().getX(), spot.pos().getZ()) > spot.pos().getY();
        int depth = !roofed ? Math.min(spot.steps(), 10) : 12 + 2 * Math.min(spot.steps(), 60);
        return depth + (walls == 1 || walls == 2 ? 6 : 0);
    }

    /** The stash faces the first side someone can stand on. */
    private static Direction facing(Placement placement, BlockPos stash) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (placement.spots().stream().anyMatch(s -> s.pos().equals(stash.relative(side)))) {
                return side;
            }
        }
        return Direction.NORTH;
    }

    /** A random spot with room for this mob, well apart from the others if it can be, and inside rather than around the edge. */
    private static BlockPos guardSpot(ServerLevel level, List<Spot> spots, List<BlockPos> taken, EntityType<?> type) {
        List<Spot> shuffled = new ArrayList<>(spots);
        Collections.shuffle(shuffled, new java.util.Random(level.getRandom().nextLong()));
        shuffled.sort(Comparator.comparing(s -> !s.inside()));
        for (int apart : new int[] {5, 3, 1}) {
            for (Spot spot : shuffled) {
                if (taken.stream().allMatch(t -> t.distSqr(spot.pos()) >= apart * apart) && fits(level, type, spot.pos())) {
                    return spot.pos();
                }
            }
        }
        return null;
    }

    private static boolean fits(ServerLevel level, EntityType<?> type, BlockPos pos) {
        return level.noCollision(type.getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5));
    }

    // ---- The guards ----

    private static void spawnLeader(ServerLevel level, Site site, Encounter encounter, int danger) {
        Mob leader = spawn(level, encounter.leader(), site.leaderPos, danger, LEADER_LEASH, site.leaderName);
        site.leader = leader == null ? null : leader.getUUID();
        EncounterData.get(level.getServer()).setDirty();
    }

    private static Mob spawn(ServerLevel level, Encounter.Fighter fighter, BlockPos pos, int danger, int leash, String name) {
        if (!(fighter.type().create(level) instanceof Mob mob)) {
            Bobquest.LOGGER.error("Encounter fighter {} isn't a mob", EntityType.getKey(fighter.type()));
            return null;
        }
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
        SpawnGroupData group = mob instanceof Zombie ? new Zombie.ZombieGroupData(false, false) : null;
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, group);
        fighter.equipment().forEach((slot, item) -> {
            ItemStack stack = new ItemStack(item);
            if (slot == EquipmentSlot.HEAD) {
                // A helmet keeps the undead from burning by day, so it must last, and then must not drop.
                stack.set(DataComponents.UNBREAKABLE, new Unbreakable(false));
                mob.setDropChance(slot, 0);
            }
            mob.setItemSlot(slot, stack);
        });
        mob.setCanPickUpLoot(false);
        mob.setPersistenceRequired();
        if (name != null) {
            mob.setCustomName(Component.literal(name).withStyle(ChatFormatting.GOLD));
            mob.setCustomNameVisible(true);
        }
        AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            double multiplier = fighter.health() * (1 + HEALTH_PER_STEP * (danger - 1));
            health.addOrReplacePermanentModifier(new AttributeModifier(HEALTH_ID, multiplier - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            mob.setHealth(mob.getMaxHealth());
        }
        CompoundTag guard = new CompoundTag();
        guard.put("home", NbtUtils.writeBlockPos(pos));
        guard.putInt("leash", leash);
        guard.putDouble("damage", 1 + DAMAGE_PER_STEP * (danger - 1));
        mob.getPersistentData().put(GUARD_TAG, guard);
        return level.addFreshEntity(mob) ? mob : null;
    }

    public static boolean isGuard(Entity entity) {
        return entity.getPersistentData().contains(GUARD_TAG);
    }

    /** Guards drift back to their posts; vanilla doesn't save that, so it is set again each time one loads. */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof PathfinderMob mob && isGuard(mob)) {
            CompoundTag guard = mob.getPersistentData().getCompound(GUARD_TAG);
            NbtUtils.readBlockPos(guard, "home").ifPresent(home -> {
                mob.restrictTo(home, guard.getInt("leash"));
                mob.goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(mob, 1.0));
            });
        }
    }

    /** Covers arrows as well as melee, which an attack damage attribute wouldn't. */
    @SubscribeEvent
    static void onDamage(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (attacker != null && isGuard(attacker)) {
            event.setAmount((float) (event.getAmount() * attacker.getPersistentData().getCompound(GUARD_TAG).getDouble("damage")));
        }
    }

    // ---- Clearing ----

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level() instanceof ServerLevel level && isGuard(event.getEntity())) {
            Site site = EncounterData.get(level.getServer()).ledBy(event.getEntity().getUUID());
            if (site != null) {
                clear(level, site);
                dropArtifact(level, site, event.getEntity());
                List<ServerPlayer> players = credited(level, site, event.getEntity());
                NeoForge.EVENT_BUS.post(new BobquestEvent.LeaderKilled(level.getServer(), site.place, event.getEntity(), site.leaderName, players));
                History.clear(level.getServer(), site.place, players);
            }
        }
    }

    /**
     * Whoever killed the leader, with their party members near the stash. If no player did (a fall, or
     * a summoned creature), the player nearest the leader stands in for the killer.
     */
    private static List<ServerPlayer> credited(ServerLevel level, Site site, LivingEntity leader) {
        ServerPlayer killer = leader.getKillCredit() instanceof ServerPlayer player ? player
                : (ServerPlayer) level.getNearestPlayer(leader.getX(), leader.getY(), leader.getZ(), CLEARED_RANGE, p -> !p.isSpectator());
        return killer == null ? List.of()
                : PartyService.credited(killer, member -> member.blockPosition().closerThan(site.stash, CLEARED_RANGE));
    }

    /** The leader may have carried an artifact, which now lies where they fell. */
    private static void dropArtifact(ServerLevel level, Site site, Entity leader) {
        Encounter encounter = Encounters.get(site.encounter);
        Artifact artifact = encounter == null ? null : encounter.artifact().orElse(null);
        if (artifact != null) {
            ArtifactHunt.searchBody(level, artifact, site.place, leader);
        }
    }

    /** A leader that vanishes without dying (the server went peaceful, or it turned into something else) is put back later. */
    @SubscribeEvent
    static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity().getRemovalReason() == Entity.RemovalReason.DISCARDED
                && isGuard(event.getEntity())) {
            EncounterData data = EncounterData.get(level.getServer());
            Site site = data.ledBy(event.getEntity().getUUID());
            if (site != null) {
                site.leader = null;
                data.setDirty();
            }
        }
    }

    private static void clear(ServerLevel level, Site site) {
        site.status = Status.CLEARED;
        site.leader = null;
        EncounterData.get(level.getServer()).setDirty();
        if (level.isLoaded(site.stash)) {
            openBlock(level, site);
        }
        for (ServerPlayer player : level.players()) {
            if (player.blockPosition().closerThan(site.stash, CLEARED_RANGE)) {
                player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 20));
                player.connection.send(new ClientboundSetSubtitleTextPacket(
                        Component.translatable("bobquest.encounter.cleared").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
                player.connection.send(new ClientboundSetTitleTextPacket(site.place.name().copy().withStyle(ChatFormatting.GREEN)));
                player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 0.5f, 1.2f);
            }
        }
        Journal.syncAll(level.getServer());
    }

    /** Catches up on what couldn't happen while the place was unloaded. */
    public static void refresh(ServerLevel level, Site site) {
        if (!level.isLoaded(site.stash)) {
            return;
        }
        if (site.status == Status.CLEARED) {
            openBlock(level, site);
        } else if (site.status == Status.GUARDED && site.leader == null && level.getDifficulty() != Difficulty.PEACEFUL) {
            Encounter encounter = Encounters.get(site.encounter);
            if (encounter != null && level.isLoaded(site.leaderPos)) {
                spawnLeader(level, site, encounter, Regions.danger(level, site.stash));
            }
        }
    }

    private static void openBlock(ServerLevel level, Site site) {
        BlockState state = level.getBlockState(site.stash);
        if (state.is(ModBlocks.STASH.get()) && state.getValue(StashBlock.LOCKED)) {
            level.setBlockAndUpdate(site.stash, state.setValue(StashBlock.LOCKED, false));
            level.playSound(null, site.stash, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 1, 1);
        }
    }

    // ---- The stash ----

    /**
     * This player's share of a cleared place's stash; null while it is sealed. New loot comes in the first
     * time they open it after each clear.
     */
    public static SimpleContainer openShare(ServerLevel level, Site site, ServerPlayer player) {
        if (site.status != Status.CLEARED) {
            return null;
        }
        UUID id = player.getUUID();
        SimpleContainer share = site.share(id);
        Encounter encounter = Encounters.get(site.encounter);
        if (encounter != null && site.tries.take(id)) {
            if (share == null) {
                share = site.addShare(id);
            }
            int danger = Regions.danger(level, site.stash);
            ItemStack unique = UniqueDrops.roll(player, site.tries, encounter.uniques(), encounter.lootStep(danger), level.getRandom());
            Refills.addLoot(share, player, site.stash, encounter.lootAt(danger), unique, UniqueDrops.SLOT);
            EncounterData.get(level.getServer()).setDirty();
        }
        return share;
    }
}
