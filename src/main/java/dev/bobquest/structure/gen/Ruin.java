package dev.bobquest.structure.gen;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Knocks the top off a blueprint for ruins. Above half weathering, everything over a tilted,
 * slightly ragged cut is removed (the floor layer always stays), and some rubble lands on the
 * ground floor. At full weathering the cut is about 60% of the way down.
 */
public final class Ruin {
    private Ruin() {
    }

    public static void collapse(Blueprint b, RandomSource random, float weathering) {
        float severity = Mth.clamp((weathering - 0.5f) * 2, 0, 1);
        if (severity <= 0) {
            return;
        }
        BlockPos lo = b.min(), hi = b.max();
        int height = hi.getY();
        float cx = (lo.getX() + hi.getX()) / 2f, cz = (lo.getZ() + hi.getZ()) / 2f;
        float tiltX = (random.nextFloat() - 0.5f) * 1.2f, tiltZ = (random.nextFloat() - 0.5f) * 1.2f;
        float cut = height - severity * height * 0.6f;
        List<BlockPos> gone = new ArrayList<>();
        int[] rag = new int[(hi.getX() - lo.getX() + 1) * (hi.getZ() - lo.getZ() + 1)];
        for (int i = 0; i < rag.length; i++) {
            rag[i] = random.nextInt(3) - 1;
        }
        for (var e : b.blocks().entrySet()) {
            BlockPos p = e.getKey();
            if (p.getY() <= 0) {
                continue;
            }
            int col = (p.getX() - lo.getX()) * (hi.getZ() - lo.getZ() + 1) + (p.getZ() - lo.getZ());
            float limit = cut + tiltX * (p.getX() - cx) + tiltZ * (p.getZ() - cz) + rag[col];
            if (p.getY() > Math.max(2, limit)) {
                gone.add(p);
            }
        }
        int rubble = 0;
        for (BlockPos p : gone) {
            BlockState state = b.get(p);
            b.remove(p);
            if (!Blueprint.isAirLike(state) && state.isSolid() && random.nextFloat() < 0.08f * severity) {
                rubble++;
            }
        }
        // Rubble on free ground-floor cells inside the walls.
        List<BlockPos> floor = new ArrayList<>();
        for (var e : b.blocks().entrySet()) {
            BlockPos p = e.getKey();
            if (p.getY() == 1 && e.getValue().isAir() && b.get(p.below()) != null && b.get(p.below()).isSolid()) {
                floor.add(p);
            }
        }
        for (int i = 0; i < rubble && !floor.isEmpty(); i++) {
            BlockPos p = floor.remove(random.nextInt(floor.size()));
            b.set(p, random.nextBoolean() ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.GRAVEL.defaultBlockState());
        }
    }
}
