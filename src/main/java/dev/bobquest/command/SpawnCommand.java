package dev.bobquest.command;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import dev.bobquest.Bobquest;
import dev.bobquest.castle.Castle;
import dev.bobquest.discovery.Discovery;
import dev.bobquest.discovery.Place;
import dev.bobquest.structure.StarterTavern;
import dev.bobquest.town.Town;
import dev.bobquest.town.TownService;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * /bobquest spawn all          build one of each of our places on fitting ground near the caller
 * /bobquest spawn <structure>  build one structure, also another mod's
 * For operators. Unlike /place structure, this records the structure in its chunks as world generation does, so it can be
 * discovered and gets its guards, leader and stash.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class SpawnCommand {
    private static final TagKey<Structure> OURS = TagKey.create(Registries.STRUCTURE, Bobquest.id("generated_places"));
    private static final DynamicCommandExceptionType UNKNOWN = new DynamicCommandExceptionType(
            id -> Component.translatable("bobquest.command.spawn.unknown", id));
    /** How far out to look, in chunks. Every second chunk is tried. */
    private static final int NEAREST = 2, FARTHEST = 20;
    /** Blocks kept free round the caller, and round the starter tavern and its shrines. */
    private static final int ROOM = 6, TAVERN_ROOM = 48, TOWN_ROOM = 150;

    private SpawnCommand() {
    }

    @SubscribeEvent
    static void onRegister(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("bobquest").then(Commands.literal("spawn")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("all").executes(ctx -> spawnAll(ctx.getSource())))
                .then(Commands.argument("structure", ResourceLocationArgument.id())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(structures(ctx.getSource().getLevel())
                                .holders().filter(holder -> holder.is(Discovery.DISCOVERABLE)).map(holder -> holder.key().location()), builder))
                        .executes(ctx -> spawnOne(ctx.getSource(), ResourceLocationArgument.getId(ctx, "structure"))))));
    }

    private static Registry<Structure> structures(ServerLevel level) {
        return level.registryAccess().registryOrThrow(Registries.STRUCTURE);
    }

    private static int spawnAll(CommandSourceStack source) {
        int built = 0;
        for (Holder<Structure> structure : structures(source.getLevel()).getTagOrEmpty(OURS)) {
            built += spawn(source, structure);
        }
        return built;
    }

    private static int spawnOne(CommandSourceStack source, ResourceLocation id) throws CommandSyntaxException {
        Holder<Structure> structure = structures(source.getLevel()).getHolder(ResourceKey.create(Registries.STRUCTURE, id))
                .orElseThrow(() -> UNKNOWN.create(id.toString()));
        return spawn(source, structure);
    }

    /** Builds one and tells the caller where, with a link to go there. */
    private static int spawn(CommandSourceStack source, Holder<Structure> structure) {
        ServerLevel level = source.getLevel();
        Component name = Place.name(structure.unwrapKey().orElseThrow().location());
        StructureStart start = build(level, structure.value(), BlockPos.containing(source.getPosition()), source.getRotation().y);
        if (start == null) {
            source.sendFailure(Component.translatable("bobquest.command.spawn.no_room", name));
            return 0;
        }
        BoundingBox box = start.getBoundingBox();
        BlockPos beside = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(box.minX(), 0, box.minZ()));
        String spot = beside.getX() + " " + beside.getY() + " " + beside.getZ();
        Component link = Component.literal("[" + spot + "]").withStyle(style -> style.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/tp @s " + spot)));
        source.sendSuccess(() -> Component.translatable("bobquest.command.spawn", name, link), true);
        return 1;
    }

    /** Builds the structure on the nearest fitting ground, preferably ahead, and records it. Null if nowhere fits. */
    public static StructureStart build(ServerLevel level, Structure structure, BlockPos from, float yaw) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        for (ChunkPos chunk : candidates(new ChunkPos(from), yaw)) {
            StructureStart start = structure.generate(level.registryAccess(), generator, generator.getBiomeSource(),
                    level.getChunkSource().randomState(), level.getStructureManager(), level.getSeed(), chunk, 0, level, biome -> true);
            if (start.isValid() && isFree(level, start, from)) {
                place(level, generator, start);
                return start;
            }
        }
        return null;
    }

    private static List<ChunkPos> candidates(ChunkPos from, float yaw) {
        double aheadX = -Mth.sin(yaw * Mth.DEG_TO_RAD), aheadZ = Mth.cos(yaw * Mth.DEG_TO_RAD);
        List<ChunkPos> chunks = new ArrayList<>();
        for (int dx = -FARTHEST; dx <= FARTHEST; dx += 2) {
            for (int dz = -FARTHEST; dz <= FARTHEST; dz += 2) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) >= NEAREST) {
                    chunks.add(new ChunkPos(from.x + dx, from.z + dz));
                }
            }
        }
        // Behind the caller counts as twice as far.
        chunks.sort(Comparator.comparingDouble(chunk -> {
            double dx = chunk.x - from.x, dz = chunk.z - from.z, distance = Math.sqrt(dx * dx + dz * dz);
            return distance * 1.5 - 0.5 * (dx * aheadX + dz * aheadZ);
        }));
        return chunks;
    }

    /** Whether it would stand clear of the caller, the starter tavern, the castle, claimed towns and other structures. */
    private static boolean isFree(ServerLevel level, StructureStart start, BlockPos from) {
        BoundingBox box = start.getBoundingBox();
        if (near(box, from, ROOM)) {
            return false;
        }
        if (level == level.getServer().overworld()
                && StarterTavern.spawn(level).filter(tavern -> near(box, tavern, TAVERN_ROOM)).isPresent()) {
            return false;
        }
        for (Town town : TownService.towns(level.getServer()).all()) {
            if (town.dimension().equals(level.dimension()) && near(box, town.charter(), TOWN_ROOM)) {
                return false;
            }
        }
        Castle castle = Castle.get(level.getServer());
        return box.intersectingChunks().noneMatch(chunk ->
                castle.contains(level, chunk.getMiddleBlockPosition(box.maxY()))
                        || level.structureManager().startsForStructure(chunk, any -> true).stream()
                        .anyMatch(other -> other.isValid() && other.getBoundingBox().intersects(box)));
    }

    /** Whether the box comes within this many blocks of the spot, at any height. */
    private static boolean near(BoundingBox box, BlockPos pos, int blocks) {
        return box.intersects(pos.getX() - blocks, pos.getZ() - blocks, pos.getX() + blocks, pos.getZ() + blocks);
    }

    private static void place(ServerLevel level, ChunkGenerator generator, StructureStart start) {
        List<ChunkPos> chunks = start.getBoundingBox().intersectingChunks().toList();
        chunks.forEach(chunk -> level.getChunk(chunk.x, chunk.z));
        for (ChunkPos chunk : chunks) {
            start.placeInChunk(level, level.structureManager(), generator, level.getRandom(),
                    new BoundingBox(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(),
                            chunk.getMaxBlockX(), level.getMaxBuildHeight(), chunk.getMaxBlockZ()), chunk);
        }
        ChunkPos home = start.getChunkPos();
        level.getChunk(home.x, home.z).setStartForStructure(start.getStructure(), start);
        chunks.forEach(chunk -> level.getChunk(chunk.x, chunk.z).addReferenceForStructure(start.getStructure(), home.toLong()));
    }
}
