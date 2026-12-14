package dev.bobquest.discovery;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import dev.bobquest.refill.Refills;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * Finds a place near a spot that nobody has to have seen yet. It asks the world's seed the way
 * {@code /locate} does, so it never generates land. Looks cost a little, so callers cap them and
 * keep the answer.
 */
public final class PlaceFinder {
    private record Candidate(Holder<StructureSet> set, ChunkPos chunk) {
    }

    private PlaceFinder() {
    }

    /**
     * The first place within {@code range} chunks that passes both tests, or null.
     *
     * @param maxChecks spots asked whether a structure could be there
     * @param maxLooks  spots where that's then made sure of, which costs more
     * @param random    order to try them in; null tries the nearest first
     */
    public static Place find(ServerLevel level, ChunkPos middle, int range, int maxChecks, int maxLooks,
            Predicate<Holder<Structure>> kinds, Predicate<Place> wanted, RandomSource random) {
        if (!level.structureManager().shouldGenerateStructures()) {
            return null;
        }
        List<Candidate> candidates = candidates(level, middle, range, kinds);
        if (random != null) {
            Util.shuffle(candidates, random);
        } else {
            candidates.sort(Comparator.comparingInt(c -> c.chunk.distanceSquared(middle)));
        }
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        int checks = 0;
        int looks = 0;
        for (Candidate candidate : candidates) {
            for (StructureSet.StructureSelectionEntry entry : candidate.set.value().structures()) {
                Structure structure = entry.structure().value();
                ResourceLocation id = structures.getKey(structure);
                if (id == null || !kinds.test(entry.structure())) {
                    continue;
                }
                Place place = new Place(level.dimension(), id, candidate.chunk.toLong());
                if (!wanted.test(place)) {
                    continue;
                }
                if (checks++ >= maxChecks || looks >= maxLooks) {
                    return null;
                }
                if (level.structureManager().checkStructurePresence(candidate.chunk, structure, candidate.set.value().placement(), false)
                        == StructureCheckResult.START_NOT_PRESENT) {
                    continue;
                }
                looks++;
                if (Refills.structure(level, place) != null) {
                    return place;
                }
            }
        }
        return null;
    }

    /** Every spot in range where the world's seed may put a structure of these kinds. Only arithmetic, so cheap. */
    private static List<Candidate> candidates(ServerLevel level, ChunkPos middle, int range, Predicate<Holder<Structure>> kinds) {
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        List<Candidate> candidates = new ArrayList<>();
        for (Holder<StructureSet> set : state.possibleStructureSets()) {
            if (!(set.value().placement() instanceof RandomSpreadStructurePlacement placement)
                    || set.value().structures().stream().noneMatch(e -> kinds.test(e.structure()))) {
                continue;
            }
            int spacing = placement.spacing();
            for (int x = Math.floorDiv(middle.x - range, spacing); x <= Math.floorDiv(middle.x + range, spacing); x++) {
                for (int z = Math.floorDiv(middle.z - range, spacing); z <= Math.floorDiv(middle.z + range, spacing); z++) {
                    ChunkPos chunk = placement.getPotentialStructureChunk(state.getLevelSeed(), x * spacing, z * spacing);
                    if (chunk.getChessboardDistance(middle) <= range && placement.isStructureChunk(state, chunk.x, chunk.z)) {
                        candidates.add(new Candidate(set, chunk));
                    }
                }
            }
        }
        return candidates;
    }
}
