package dev.bobquest.structure;

import java.util.Optional;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import net.minecraft.core.BlockPos;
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
 * data structure block with the metadata {@code spawn} marks where players appear.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class StarterTavern {
    public static final String SPAWN_MARKER = "spawn";
    private static final String ARRIVED = Bobquest.MODID + ":arrived";
    private static final int MARGIN = 2;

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
            return;
        }
        BlockPos spawn = buildAt(level, level.getSharedSpawnPos());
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
        CompoundTag tag = player.getPersistentData();
        if (tag.getBoolean(ARRIVED)) {
            return false;
        }
        tag.putBoolean(ARRIVED, true);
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
        prepareGround(level, origin, size);
        return place(level, origin);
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

    /** Clears trees and hills over the footprint (plus a margin) and fills dips under it with dirt. */
    private static void prepareGround(ServerLevel level, BlockPos origin, Vec3i size) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -MARGIN; x < size.getX() + MARGIN; x++) {
            for (int z = -MARGIN; z < size.getZ() + MARGIN; z++) {
                boolean inside = x >= 0 && z >= 0 && x < size.getX() && z < size.getZ();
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
