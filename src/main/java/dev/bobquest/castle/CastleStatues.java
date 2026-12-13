package dev.bobquest.castle;

import java.util.Map;

import dev.bobquest.artifact.Artifact;
import dev.bobquest.artifact.PedestalBlock;
import dev.bobquest.registry.ModBlocks;
import dev.bobquest.structure.gen.Blueprint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;

/**
 * The artifacts' place in the castle: a row of pedestals across the lawns in front of the great
 * hall, three on each side of the path, and the statue that rises on each. Pedestals are part of
 * {@link CastleBuilds#grounds}; statues aren't, so rebuilding the grounds leaves them standing.
 * A statue keeps to the 3 by 3 blocks over its pedestal, {@link #HEIGHT} high, and faces the gate.
 */
public final class CastleStatues {
    /** How many blocks high the space over a pedestal is that its statue may fill. */
    public static final int HEIGHT = 4;

    /** Where each pedestal stands, west to east, in the castle's own coordinates. */
    private static final Map<Artifact, BlockPos> SPOTS = Map.of(
            Artifact.DROWNED_BELL, new BlockPos(20, 1, 30),
            Artifact.CINDER_HEART, new BlockPos(24, 1, 30),
            Artifact.GRAVEKEEPERS_LANTERN, new BlockPos(28, 1, 30),
            Artifact.BANDIT_KINGS_CROWN, new BlockPos(36, 1, 30),
            Artifact.WAYFARERS_BOOT, new BlockPos(40, 1, 30),
            Artifact.HOLLOW_STAR, new BlockPos(44, 1, 30));

    private CastleStatues() {
    }

    public static BlockPos spot(Artifact artifact) {
        return SPOTS.get(artifact);
    }

    /** Every pedestal with the slabs round it, to add to the grounds. */
    static void pedestals(Blueprint b) {
        for (Artifact artifact : Artifact.values()) {
            BlockPos p = spot(artifact);
            b.fill(p.getX() - 1, 1, p.getZ() - 1, p.getX() + 1, 1, p.getZ() + 1, CastleBuilds.slab(Blocks.STONE_BRICK_SLAB));
            b.set(p, ModBlocks.ARTIFACT_PEDESTAL.get().defaultBlockState().setValue(PedestalBlock.ARTIFACT, artifact));
            b.mark(Blueprint.REACH, p.offset(0, 0, -2));
        }
    }

    /** Only the pedestals, for castles built before there were any. */
    static Blueprint pedestals() {
        Blueprint b = new Blueprint();
        b.mark(Blueprint.DOOR, CastleBuilds.GATE);
        pedestals(b);
        return b;
    }

    /** The whole space over an artifact's pedestal: its statue, or air if it isn't {@code there}. */
    public static Blueprint statue(Artifact artifact, boolean there) {
        Blueprint b = new Blueprint();
        b.mark(Blueprint.DOOR, CastleBuilds.GATE);
        BlockPos p = spot(artifact);
        b.fill(p.getX() - 1, 2, p.getZ() - 1, p.getX() + 1, 1 + HEIGHT, p.getZ() + 1, Blocks.AIR.defaultBlockState());
        if (there) {
            new Sculptor(b, p).carve(artifact);
        }
        return b;
    }

    /** Sets blocks by their offset from the pedestal: x to the side, y up, z negative towards the gate. */
    private record Sculptor(Blueprint b, BlockPos base) {
        void set(int x, int y, int z, BlockState state) {
            b.set(base.offset(x, y, z), state);
        }

        void set(int x, int y, int z, Block block) {
            set(x, y, z, block.defaultBlockState());
        }

        void carve(Artifact artifact) {
            switch (artifact) {
                // A real bell, hung in a frame of prismarine over a light.
                case DROWNED_BELL -> {
                    for (int x = -1; x <= 1; x += 2) {
                        for (int y = 1; y <= 3; y++) {
                            set(x, y, 0, Blocks.PRISMARINE_WALL);
                        }
                        set(x, 4, 0, CastleBuilds.slab(Blocks.DARK_PRISMARINE_SLAB));
                    }
                    set(0, 4, 0, Blocks.DARK_PRISMARINE);
                    set(0, 3, 0, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING)
                            .setValue(BellBlock.FACING, Direction.NORTH));
                    set(0, 1, 0, Blocks.SEA_LANTERN);
                }
                // A boot seen from the side, with a pale cuff.
                case WAYFARERS_BOOT -> {
                    set(-1, 1, 0, CastleBuilds.stair(Blocks.DARK_OAK_STAIRS, Direction.EAST, false));
                    for (int x = 0; x <= 1; x++) {
                        set(x, 1, 0, Blocks.DARK_OAK_PLANKS);
                        set(x, 2, 0, Blocks.BROWN_TERRACOTTA);
                        set(x, 3, 0, Blocks.BROWN_TERRACOTTA);
                        set(x, 4, 0, CastleBuilds.slab(Blocks.SMOOTH_QUARTZ_SLAB));
                    }
                }
                // A heart of nether brick that glows in the middle.
                case CINDER_HEART -> {
                    set(0, 1, 0, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
                    set(0, 2, 0, Blocks.RED_NETHER_BRICKS);
                    set(0, 3, 0, Blocks.MAGMA_BLOCK);
                    for (int x = -1; x <= 1; x += 2) {
                        set(x, 2, 0, CastleBuilds.stair(Blocks.RED_NETHER_BRICK_STAIRS, x < 0 ? Direction.EAST : Direction.WEST, true));
                        set(x, 3, 0, Blocks.RED_NETHER_BRICKS);
                        set(x, 4, 0, CastleBuilds.slab(Blocks.RED_NETHER_BRICK_SLAB));
                    }
                }
                // Two soul lanterns on a crossbar.
                case GRAVEKEEPERS_LANTERN -> {
                    set(0, 1, 0, Blocks.POLISHED_DEEPSLATE);
                    set(0, 2, 0, Blocks.DEEPSLATE_TILE_WALL);
                    set(0, 3, 0, Blocks.DEEPSLATE_TILE_WALL);
                    for (int x = -1; x <= 1; x++) {
                        set(x, 4, 0, Blocks.DARK_OAK_FENCE);
                    }
                    for (int x = -1; x <= 1; x += 2) {
                        set(x, 3, 0, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                    }
                }
                // A crown on a red cushion, with an emerald at the front.
                case BANDIT_KINGS_CROWN -> {
                    set(0, 1, 0, Blocks.STRIPPED_DARK_OAK_LOG);
                    set(0, 2, 0, Blocks.RED_WOOL);
                    for (int x = -1; x <= 1; x++) {
                        for (int z = -1; z <= 1; z++) {
                            set(x, 3, z, x == 0 && z == 0 ? Blocks.RED_WOOL : x == 0 && z == -1 ? Blocks.EMERALD_BLOCK : Blocks.GOLD_BLOCK);
                            if (x != 0 && z != 0) {
                                set(x, 4, z, Blocks.GOLD_BLOCK);
                            }
                        }
                    }
                }
                // Rods of light round a dark middle.
                case HOLLOW_STAR -> {
                    set(0, 1, 0, Blocks.PURPUR_PILLAR);
                    set(0, 3, 0, Blocks.BLACK_STAINED_GLASS);
                    for (Direction d : Direction.values()) {
                        set(d.getStepX(), 3 + d.getStepY(), d.getStepZ(), Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, d));
                    }
                }
            }
        }
    }
}
