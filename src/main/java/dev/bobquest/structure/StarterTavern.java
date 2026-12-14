package dev.bobquest.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.blessing.Blessing;
import dev.bobquest.structure.gen.Blueprint;
import dev.bobquest.structure.gen.BuildingPlacer;
import dev.bobquest.structure.gen.BuildingType;
import dev.bobquest.structure.gen.Shrines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Builds the starter tavern at spawn when a new world is created, and starts players inside it:
 * on their first join, and on respawn when they have no bed. Vanilla would drop them on the roof,
 * since it spawns players on the highest block. The build is {@code bobquest:starter_tavern}; a
 * data structure block with the metadata {@code spawn} marks where players appear. Three shrines
 * (Stone, Ward, Hearth) and the tavern's waystone stand in front of it.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class StarterTavern {
    public static final String SPAWN_MARKER = "spawn";
    private static final String ARRIVED = Bobquest.MODID + ":arrived";
    private static final int MARGIN = 2;
    /** Where the spawn marker sits in the tavern build, from its lower corner; its door is at x 4 on the north side. */
    private static final Vec3i SPAWN_IN_TAVERN = new Vec3i(4, 1, 6);
    private static final Blessing[] SPAWN_SHRINES = {Blessing.STONE, Blessing.WARD, Blessing.HEARTH};
    /** Each spawn shrine's door spot, along the tavern's front from its lower corner, four blocks out. */
    private static final int[] SHRINE_X = {-2, 4, 10};

    private StarterTavern() {
    }

    /** Marks a new overworld as owed a tavern; it's built once the spawn chunks exist. */
    @SubscribeEvent
    public static void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD
                && !(level.getServer() instanceof GameTestServer) && Config.STARTER_TAVERN.get()) {
            Data data = data(level);
            data.pending = true;
            data.setDirty();
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        ServerLevel level = event.getServer().overworld();
        Data data = data(level);
        if (!data.pending) {
            // Worlds from before waystones: give their tavern one.
            if (data.spawn != null && !(event.getServer() instanceof GameTestServer)
                    && dev.bobquest.journal.Travel.waystones(event.getServer()).tavern() == null) {
                buildWaystone(level, data.spawn);
            }
            return;
        }
        BlockPos spawn = buildAt(level, level.getSharedSpawnPos());
        buildShrines(level, spawn);
        buildWaystone(level, spawn);
        buildBountyBoard(level, spawn);
        data.pending = false;
        data.spawn = spawn;
        data.setDirty();
        level.setDefaultSpawnPos(spawn, 0);
        Bobquest.LOGGER.info("Built the starter tavern at {}", spawn);
    }

    @SubscribeEvent
    public static void onLogIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            welcome(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!event.isEndConquered() && event.getEntity() instanceof ServerPlayer player && player.getRespawnPosition() == null) {
            spawn(player.serverLevel()).ifPresent(pos -> moveTo(player, pos));
        }
    }

    /** Moves a player into the tavern on their first visit. Returns whether they were moved. */
    public static boolean welcome(ServerPlayer player) {
        // Only this inner tag is kept when a player dies. Older versions set the flag outside it.
        CompoundTag data = player.getPersistentData();
        CompoundTag kept = data.getCompound(Player.PERSISTED_NBT_TAG);
        boolean arrived = kept.getBoolean(ARRIVED) || data.getBoolean(ARRIVED);
        kept.putBoolean(ARRIVED, true);
        data.put(Player.PERSISTED_NBT_TAG, kept);
        if (arrived) {
            return false;
        }
        Optional<BlockPos> spawn = spawn(player.serverLevel());
        spawn.ifPresent(pos -> moveTo(player, pos));
        return spawn.isPresent();
    }

    /** Where players start, if this world has a tavern. */
    public static Optional<BlockPos> spawn(ServerLevel anyLevel) {
        return Optional.ofNullable(data(anyLevel.getServer().overworld()).spawn);
    }

    /** Sets or clears the tavern spawn; for tests. */
    public static void setSpawn(ServerLevel anyLevel, BlockPos pos) {
        Data data = data(anyLevel.getServer().overworld());
        data.spawn = pos;
        data.setDirty();
    }

    private static void moveTo(ServerPlayer player, BlockPos pos) {
        ServerLevel overworld = player.server.overworld();
        player.teleportTo(overworld, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), 0);
    }

    /**
     * Builds the tavern centred on {@code site}, sitting on the ground there: clears what's above,
     * fills gaps below with dirt, and places the build. Returns where players should appear.
     */
    public static BlockPos buildAt(ServerLevel level, BlockPos site) {
        return buildAt(level, site, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, site.getX(), site.getZ()));
    }

    /** As {@link #buildAt(ServerLevel, BlockPos)}, looking for the ground downward from {@code topY}. */
    public static BlockPos buildAt(ServerLevel level, BlockPos site, int topY) {
        StructureTemplate template = template(level);
        Vec3i size = template.getSize();
        // The first air above solid ground, looking past trees and plants but not through water.
        int ground = topY;
        while (ground > level.getMinBuildHeight() + 1) {
            BlockState below = level.getBlockState(new BlockPos(site.getX(), ground - 1, site.getZ()));
            if (!isLoose(below) || !below.getFluidState().isEmpty()) {
                break;
            }
            ground--;
        }
        BlockPos origin = new BlockPos(site.getX() - size.getX() / 2, ground - 1, site.getZ() - size.getZ() / 2);
        prepareGround(level, origin, size, MARGIN, true);
        return place(level, origin);
    }

    /**
     * Builds the three spawn shrines (Stone, Ward, Hearth) in a row facing the tavern's front door,
     * on ground levelled to the tavern's floor. {@code spawn} is where the tavern starts players
     * ({@link #place}'s result). Returns where the altars stand.
     */
    public static List<BlockPos> buildShrines(ServerLevel level, BlockPos spawn) {
        BlockPos origin = spawn.subtract(SPAWN_IN_TAVERN);
        prepareGround(level, origin.offset(-4, 0, -10), new Vec3i(17, 6, 10), 0, false);
        RandomSource random = level.getRandom();
        List<BlockPos> altars = new ArrayList<>();
        for (int i = 0; i < SPAWN_SHRINES.length; i++) {
            long seed = random.nextLong();
            Blueprint blueprint = Shrines.build(RandomSource.create(seed), SPAWN_SHRINES[i]);
            BuildingPlacer.Layout layout = BuildingPlacer.layout(blueprint, origin.offset(SHRINE_X[i], 1, -4), Direction.SOUTH);
            BuildingPlacer.place(level, layout, BuildingType.SHRINE.processors(), 0, seed, null);
            altars.add(layout.world(Shrines.ALTAR));
        }
        return altars;
    }

    /**
     * Sets the tavern's waystone in front of it, between the middle and right shrines (on the
     * first free block, for older worlds where something may stand there). Everyone knows it.
     */
    public static BlockPos buildWaystone(ServerLevel level, BlockPos spawn) {
        BlockPos pos = spawn.subtract(SPAWN_IN_TAVERN).offset(7, 1, -2);
        for (int i = 0; i < 6 && !level.getBlockState(pos).canBeReplaced(); i++) {
            pos = pos.above();
        }
        level.setBlock(pos, dev.bobquest.registry.ModBlocks.WAYSTONE.get().defaultBlockState(), Block.UPDATE_ALL);
        dev.bobquest.journal.Travel.placeTavern(level, pos,
                net.minecraft.network.chat.Component.translatable("bobquest.waystone.tavern").getString());
        return pos;
    }

    /** Sets a bounty board in front of the tavern, between the left and middle shrines, facing its door. */
    public static BlockPos buildBountyBoard(ServerLevel level, BlockPos spawn) {
        BlockPos pos = spawn.subtract(SPAWN_IN_TAVERN).offset(1, 1, -2);
        for (int i = 0; i < 6 && !level.getBlockState(pos).canBeReplaced(); i++) {
            pos = pos.above();
        }
        level.setBlock(pos, dev.bobquest.registry.ModBlocks.BOUNTY_BOARD.get().defaultBlockState()
                .setValue(dev.bobquest.bounty.BountyBoardBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        return pos;
    }

    /** Places the build with its lower corner at {@code origin}. Returns where players should appear. */
    public static BlockPos place(ServerLevel level, BlockPos origin) {
        StructureTemplate template = template(level);
        StructurePlaceSettings settings = new StructurePlaceSettings().addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
        StructureProcessorList processors = level.registryAccess().registryOrThrow(Registries.PROCESSOR_LIST)
                .get(ResourceKey.create(Registries.PROCESSOR_LIST, Bobquest.id("starter_tavern")));
        if (processors != null) {
            processors.list().forEach(settings::addProcessor);
        }
        template.placeInWorld(level, origin, origin, settings, level.getRandom(), Block.UPDATE_CLIENTS);
        for (StructureBlockInfo marker : template.filterBlocks(origin, new StructurePlaceSettings(), Blocks.STRUCTURE_BLOCK)) {
            if (marker.nbt() != null && SPAWN_MARKER.equals(marker.nbt().getString("metadata"))) {
                return marker.pos();
            }
        }
        Vec3i size = template.getSize();
        return origin.offset(size.getX() / 2, 1, size.getZ() / 2);
    }

    private static StructureTemplate template(ServerLevel level) {
        return level.getStructureManager().getOrCreate(Bobquest.id("starter_tavern"));
    }

    /**
     * Clears trees and hills over the footprint (plus a margin) and fills dips under it with dirt,
     * topped with grass outside a building.
     */
    private static void prepareGround(ServerLevel level, BlockPos origin, Vec3i size, int margin, boolean building) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -margin; x < size.getX() + margin; x++) {
            for (int z = -margin; z < size.getZ() + margin; z++) {
                boolean inside = building && x >= 0 && z >= 0 && x < size.getX() && z < size.getZ();
                for (int y = 1; y < size.getY() + 8; y++) {
                    pos.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    if (!level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                for (int y = 0; y > -12; y--) {
                    pos.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    BlockState state = level.getBlockState(pos);
                    if (!isLoose(state)) {
                        break;
                    }
                    BlockState fill = y == 0 && !inside ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState();
                    level.setBlock(pos, fill, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static boolean isLoose(BlockState state) {
        return state.isAir() || state.canBeReplaced() || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || !state.getFluidState().isEmpty();
    }

    private static Data data(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), "bobquest_starter_tavern");
    }

    /** Whether the tavern still has to be built, and where players start once it is. */
    public static class Data extends SavedData {
        boolean pending;
        BlockPos spawn;

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data data = new Data();
            data.pending = tag.getBoolean("pending");
            data.spawn = NbtUtils.readBlockPos(tag, "spawn").orElse(null);
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putBoolean("pending", pending);
            if (spawn != null) {
                tag.put("spawn", NbtUtils.writeBlockPos(spawn));
            }
            return tag;
        }
    }
}
