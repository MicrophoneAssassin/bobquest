package dev.bobquest.castle;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.bobquest.registry.ModBlocks;
import dev.bobquest.structure.gen.Blueprint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StonecutterBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The castle itself. There is one design: every build shares one set of local coordinates (x 0 to
 * 64 along the front, z 0 to 60 front to back, y 0 is the ground layer, the front faces north) and
 * marks {@link #GATE} as its {@link Blueprint#DOOR}, so any part can be placed again on its own and
 * land in the same spot. {@link #grounds} is the courtyard and outer walls; each
 * {@link CastleWing} owns a box and has one build per stage, from ruin to restored, that fills
 * that whole box (with air where there's nothing) so it replaces the stage before.
 */
public final class CastleBuilds {
    /** Where you stand in front of the gate; the spot the whole castle is placed by. */
    public static final BlockPos GATE = new BlockPos(32, 1, -4);
    /** The steward's table, under its canopy in the courtyard. */
    public static final BlockPos STEWARD = new BlockPos(39, 1, 16);
    /** Where players are put when the wing they stand in is rebuilt, and where the castle's travel command goes. */
    public static final BlockPos COURTYARD = new BlockPos(36, 1, 20);
    /** The waystone inside the gate, there once the gatehouse is restored. */
    public static final BlockPos WAYSTONE = new BlockPos(29, 1, 8);
    /** Roughly the middle of the castle. */
    public static final BlockPos CENTER = new BlockPos(32, 1, 28);
    /** Where the gate's guards are posted. */
    public static final List<BlockPos> GUARD_POSTS = List.of(new BlockPos(29, 1, -4), new BlockPos(35, 1, -4));
    /** Where squatters turn up. */
    public static final List<BlockPos> SQUATTER_SPOTS = List.of(new BlockPos(14, 1, 9), new BlockPos(50, 1, 9),
            new BlockPos(24, 1, 22), new BlockPos(44, 1, 25), new BlockPos(26, 1, 32), new BlockPos(40, 1, 32), new BlockPos(21, 1, 28));
    /** Lamps along the courtyard's paths once the whole castle is restored (x, z). */
    private static final int[][] LAMP_POSTS = {{30, 14}, {34, 14}, {30, 30}, {34, 30}, {22, 20}, {46, 19}, {22, 33}, {46, 25}};
    /** The lowest and highest corners of everything the castle covers. */
    public static final BlockPos MIN = new BlockPos(-1, 0, -4);
    public static final BlockPos MAX = new BlockPos(65, 30, 61);

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState BRICK = Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState COBBLE = Blocks.COBBLESTONE.defaultBlockState();
    private static final BlockState BAND = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState PLANKS = Blocks.SPRUCE_PLANKS.defaultBlockState();
    private static final BlockState LOG = Blocks.SPRUCE_LOG.defaultBlockState();
    private static final BlockState FENCE = Blocks.SPRUCE_FENCE.defaultBlockState();
    private static final BlockState GLASS = Blocks.GLASS_PANE.defaultBlockState();
    private static final BlockState BARS = Blocks.IRON_BARS.defaultBlockState();
    private static final BlockState TILES = Blocks.DEEPSLATE_TILES.defaultBlockState();

    /** A box of local coordinates, both corners included. */
    record Box(int x0, int y0, int z0, int x1, int y1, int z1) {
        boolean has(BlockPos p) {
            return p.getX() >= x0 && p.getX() <= x1 && p.getY() >= y0 && p.getY() <= y1 && p.getZ() >= z0 && p.getZ() <= z1;
        }
    }

    private CastleBuilds() {
    }

    // ---- What gets placed ----

    /**
     * The courtyard with the artifacts' pedestals, the side and back walls and the steward's canopy. The walls are ruins until
     * every wing is restored ({@code whole}); either way they replace all of the other.
     */
    public static Blueprint grounds(boolean whole) {
        Blueprint b = start();
        Blueprint walls = walls(whole);
        walls(!whole).blocks().forEach((p, state) -> {
            if (p.getY() >= 1) {
                walls.setIfEmpty(p.getX(), p.getY(), p.getZ(), AIR);
            }
        });
        b.blocks().putAll(walls.blocks());

        // Paths: gate to hall, round the well, and off to each building and the steward.
        path(b, 31, 9, 33, 35);
        path(b, 28, 18, 36, 26);
        path(b, 18, 17, 28, 19);
        path(b, 36, 16, 47, 18);
        path(b, 16, 34, 31, 35);
        path(b, 33, 22, 53, 24);
        well(b, 32, 22);
        canopy(b, 39, 16);
        CastleStatues.pedestals(b);
        b.set(STEWARD, ModBlocks.STEWARD_TABLE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        for (int[] p : LAMP_POSTS) {
            b.fill(p[0], 1, p[1], p[0], 2, p[1], whole ? FENCE : AIR);
            b.set(p[0], 3, p[1], whole ? Blocks.LANTERN.defaultBlockState() : AIR);
        }
        b.mark(Blueprint.REACH, STEWARD.south());
        b.mark(Blueprint.REACH, COURTYARD);
        SQUATTER_SPOTS.forEach(p -> b.mark(Blueprint.REACH, p));
        return b;
    }

    private static Blueprint walls(boolean whole) {
        Blueprint walls = new Blueprint();
        wallRun(walls, 10, 51, (a, d) -> new BlockPos(1 + d, 0, a), Direction.EAST);
        wallRun(walls, 10, 51, (a, d) -> new BlockPos(63 - d, 0, a), Direction.WEST);
        wallRun(walls, 9, 55, (a, d) -> new BlockPos(a, 0, 59 - d), Direction.NORTH);
        tower(walls, 4, 56, 13, 8);
        battlement(walls, 4, 56, 13);
        tower(walls, 60, 56, 13, 8);
        battlement(walls, 60, 56, 13);
        opening(walls, 3, 9, 52);
        opening(walls, 61, 9, 52);
        opening(walls, 8, 9, 57);
        opening(walls, 56, 9, 57);
        towerDoor(walls, 8, 55, Direction.EAST, whole);
        towerDoor(walls, 56, 55, Direction.WEST, whole);
        if (whole) {
            ladder(walls, 1, 56, Direction.EAST, 13);
            ladder(walls, 63, 56, Direction.WEST, 13);
        } else {
            ruin(walls, 11, 3, 11, true);
        }
        return walls;
    }

    /** A wing at a stage, filling its whole box. */
    public static Blueprint wing(CastleWing wing, int stage, Map<CastleDecor, Integer> decor) {
        Blueprint b = start();
        Blueprint built;
        Box box = box(wing);
        if (wing == CastleWing.GATEHOUSE) {
            built = front(stage >= 3);
            if (stage < 2) {
                ruin(built, 5, 4, 17, stage == 0);
                clearGate(built);
            }
            if (stage == 1) {
                scaffolds(built, true);
            } else if (stage == 2) {
                scaffolds(built, false);
            }
        } else {
            built = shell(wing);
            if (stage == 0) {
                ruin(built, 20 + wing.ordinal() * 7, 2, wing == CastleWing.HALL ? 12 : 8, true);
            } else {
                CastleRooms.raise(wing, built);
                if (stage < wing.stages().size()) {
                    CastleRooms.supplies(wing, built);
                } else {
                    CastleRooms.fit(wing, built);
                }
            }
        }
        if (stage >= wing.stages().size()) {
            for (CastleDecor slot : CastleDecor.values()) {
                if (slot.wing() == wing) {
                    built.blocks().putAll(decor(slot, decor.getOrDefault(slot, 0)));
                }
            }
        }
        if (wing == CastleWing.GATEHOUSE || stage > 0) {
            // In the ruins rubble may lie on these spots.
            built.points(Blueprint.REACH).forEach(p -> b.mark(Blueprint.REACH, p));
        }
        built.blocks().forEach((p, state) -> {
            if (box.has(p) || p.getY() == 0) {
                b.set(p, state);
            }
        });
        for (int x = box.x0; x <= box.x1; x++) {
            for (int y = 1; y <= box.y1; y++) {
                for (int z = box.z0; z <= box.z1; z++) {
                    b.setIfEmpty(x, y, z, AIR);
                }
            }
        }
        return b;
    }

    /** The blocks of a furniture slot with the given option. */
    public static Map<BlockPos, BlockState> decor(CastleDecor slot, int option) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        Block block = slot.option(option).block();
        switch (slot) {
            case BANNERS -> {
                BlockState north = block.defaultBlockState().setValue(WallBannerBlock.FACING, Direction.NORTH);
                BlockState south = north.setValue(WallBannerBlock.FACING, Direction.SOUTH);
                out.put(new BlockPos(24, 7, -2), north);
                out.put(new BlockPos(40, 7, -2), north);
                out.put(new BlockPos(32, 11, 0), north);
                out.put(new BlockPos(24, 7, 8), south);
                out.put(new BlockPos(40, 7, 8), south);
                out.put(new BlockPos(32, 11, 7), south);
            }
            case LIGHTS -> {
                BlockState standing = block.defaultBlockState();
                BlockState hanging = standing.setValue(LanternBlock.HANGING, true);
                for (int[] p : new int[][]{{32, 5, 3}, {32, 5, 5}, {24, 7, 3}, {40, 7, 3}, {24, 12, 3}, {40, 12, 3}, {32, 12, 4},
                        {4, 7, 4}, {60, 7, 4}, {4, 12, 4}, {60, 12, 4}}) {
                    out.put(new BlockPos(p[0], p[1], p[2]), hanging);
                }
                for (int[] p : new int[][]{{28, 3, -3}, {36, 3, -3}, {35, 3, 9}, {29, 3, 9}}) {
                    out.put(new BlockPos(p[0], p[1], p[2]), standing);
                }
            }
            default -> CastleRooms.decor(slot, block.defaultBlockState(), out);
        }
        return out;
    }

    /** The whole castle in one blueprint, for tests. */
    public static Blueprint whole(Map<CastleWing, Integer> stages) {
        Blueprint b = grounds(Arrays.stream(CastleWing.values()).allMatch(w -> stages.getOrDefault(w, 0) >= w.stages().size()));
        for (CastleWing wing : CastleWing.values()) {
            Blueprint w = wing(wing, stages.getOrDefault(wing, 0), new EnumMap<>(CastleDecor.class));
            w.blocks().forEach(b::set);
            w.points(Blueprint.REACH).forEach(p -> b.mark(Blueprint.REACH, p));
        }
        return b;
    }

    static Box box(CastleWing wing) {
        return switch (wing) {
            case GATEHOUSE -> new Box(-1, 0, -4, 65, 30, 9);
            case HALL -> new Box(18, 0, 35, 46, 26, 54);
            case CHAPEL -> new Box(47, 0, 25, 58, 22, 46);
            case LIBRARY -> new Box(6, 0, 26, 17, 22, 46);
            case FORGE -> new Box(6, 0, 11, 18, 14, 24);
            case TREASURY -> new Box(47, 0, 11, 58, 18, 21);
        };
    }

    private static Blueprint start() {
        Blueprint b = new Blueprint();
        b.mark(Blueprint.DOOR, GATE);
        return b;
    }

    // ---- The front: corner towers, curtain wall and gatehouse ----

    private static Blueprint front(boolean fitted) {
        Blueprint b = new Blueprint();
        wallRun(b, 9, 19, (a, d) -> new BlockPos(a, 0, 1 + d), Direction.SOUTH);
        wallRun(b, 45, 55, (a, d) -> new BlockPos(a, 0, 1 + d), Direction.SOUTH);
        // The first step of the side walls, up to where the grounds take over.
        wallRun(b, 9, 9, (a, d) -> new BlockPos(1 + d, 0, a), Direction.EAST);
        wallRun(b, 9, 9, (a, d) -> new BlockPos(63 - d, 0, a), Direction.WEST);
        for (int cx : new int[]{4, 60}) {
            tower(b, cx, 4, 13, 8);
            battlement(b, cx, 4, 13);
            slits(b, cx, 0, 4);
            slits(b, cx, 0, 10);
            opening(b, 3 + (cx == 60 ? 58 : 0), 9, 8);
        }
        for (int cx : new int[]{24, 40}) {
            tower(b, cx, 3, 16, 8, 13);
            spire(b, cx, 3, 17);
            slits(b, cx, -1, 3);
            slits(b, cx, -1, 10);
            b.fill(cx, 10, 7, cx, 11, 7, fitted ? GLASS : AIR);
        }

        // The gate between the towers: a vaulted passage, a chamber over it and a battlement.
        b.fill(29, 0, 1, 35, 0, 6, COBBLE);
        b.fill(29, 1, 1, 35, 13, 6, BRICK);
        b.fill(30, 1, 1, 34, 4, 6, AIR);
        b.fill(31, 5, 1, 33, 5, 6, AIR);
        for (int z = 1; z <= 6; z++) {
            b.set(30, 5, z, stair(Blocks.STONE_BRICK_STAIRS, Direction.WEST, true));
            b.set(34, 5, z, stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST, true));
        }
        for (int z : new int[]{1, 6}) {
            b.fill(29, 6, z, 35, 6, z, BAND);
            b.set(32, 6, z, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            b.fill(29, 8, z, 35, 8, z, BAND);
            for (int x : new int[]{30, 31, 33, 34}) {
                b.fill(x, 10, z, x, 11, z, fitted ? GLASS : AIR);
            }
        }
        b.fill(29, 8, 2, 35, 8, 5, PLANKS);
        b.fill(29, 9, 2, 35, 12, 5, AIR);
        for (int x = 29; x <= 35; x++) {
            b.set(x, 12, 0, stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH, true));
            b.set(x, 13, 0, BRICK);
            b.set(x, 14, 0, BRICK);
            b.set(x, 14, 6, BRICK);
            if ((x & 1) == 1) {
                b.set(x, 15, 0, BRICK);
                b.set(x, 15, 6, BRICK);
            }
        }

        // Ways through: tower to chamber, tower to gate roof, and onto the wall walks.
        for (int x : new int[]{28, 36}) {
            opening(b, x, 9, 3);
            opening(b, x, 14, 3);
        }
        for (int x : new int[]{8, 20, 44, 56}) {
            opening(b, x, 9, 3);
        }
        towerDoor(b, 24, 7, Direction.SOUTH, fitted);
        towerDoor(b, 40, 7, Direction.SOUTH, fitted);
        towerDoor(b, 8, 5, Direction.EAST, fitted);
        towerDoor(b, 56, 5, Direction.WEST, fitted);
        ladder(b, 24, 0, Direction.SOUTH, 13);
        ladder(b, 40, 0, Direction.SOUTH, 13);
        ladder(b, 1, 4, Direction.EAST, 13);
        ladder(b, 63, 4, Direction.WEST, 13);

        // A stone stair up the inside of each wall to its walk.
        for (int i = 0; i < 8; i++) {
            for (int z = 5; z <= 6; z++) {
                b.fill(11 + i, 0, z, 11 + i, i, z, i == 0 ? COBBLE : BRICK);
                b.fill(53 - i, 0, z, 53 - i, i, z, i == 0 ? COBBLE : BRICK);
                b.set(11 + i, i + 1, z, stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST, false));
                b.set(53 - i, i + 1, z, stair(Blocks.STONE_BRICK_STAIRS, Direction.WEST, false));
            }
        }
        path(b, 30, -4, 34, 9);
        if (fitted) {
            fitGatehouse(b);
        }
        return b;
    }

    /** Doors, furniture and the waystone: what the last stage adds. */
    private static void fitGatehouse(Blueprint b) {
        // The raised portcullis, its winch in the chamber above, and the waystone.
        for (int x = 31; x <= 33; x++) {
            b.set(x, 5, 1, BARS);
        }
        b.set(WAYSTONE.below(), BAND);
        b.set(WAYSTONE, ModBlocks.WAYSTONE.get().defaultBlockState());
        for (int x : new int[]{31, 33}) {
            b.set(x, 9, 2, LOG);
            b.set(x, 10, 2, Blocks.CHAIN.defaultBlockState());
            b.set(x, 11, 2, Blocks.CHAIN.defaultBlockState());
            b.set(x, 12, 2, Blocks.CHAIN.defaultBlockState());
        }
        b.set(32, 9, 2, Blocks.GRINDSTONE.defaultBlockState().setValue(GrindstoneBlock.FACE, AttachFace.FLOOR)
                .setValue(GrindstoneBlock.FACING, Direction.SOUTH));
        for (int x = 30; x <= 34; x++) {
            b.set(x, 9, 4, Blocks.GRAY_CARPET.defaultBlockState());
        }
        b.set(29, 9, 5, barrel(Direction.UP));
        b.set(35, 9, 5, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());

        // West tower: the guards' quarters.
        bed(b, 22, 2, Direction.NORTH);
        bed(b, 26, 2, Direction.NORTH);
        b.set(21, 1, 4, barrel(Direction.UP));
        b.set(27, 1, 4, Blocks.CRAFTING_TABLE.defaultBlockState());
        b.set(22, 9, 5, barrel(Direction.UP));
        b.set(26, 9, 5, Blocks.BOOKSHELF.defaultBlockState());

        // East tower: the armory.
        b.set(37, 1, 2, Blocks.SMITHING_TABLE.defaultBlockState());
        b.set(37, 1, 4, barrel(Direction.EAST));
        b.set(37, 2, 4, barrel(Direction.EAST));
        b.set(43, 1, 2, Blocks.GRINDSTONE.defaultBlockState().setValue(GrindstoneBlock.FACE, AttachFace.FLOOR)
                .setValue(GrindstoneBlock.FACING, Direction.WEST));
        b.set(43, 1, 4, Blocks.STONECUTTER.defaultBlockState().setValue(StonecutterBlock.FACING, Direction.WEST));
        b.set(38, 9, 5, Blocks.FLETCHING_TABLE.defaultBlockState());
        b.set(42, 9, 5, Blocks.TARGET.defaultBlockState());

        // Lamp posts at the road and inside the gate (the lamps are a furniture slot).
        for (int[] p : new int[][]{{28, -3}, {36, -3}, {29, 9}, {35, 9}}) {
            b.fill(p[0], 1, p[1], p[0], 2, p[1], FENCE);
        }
        b.mark(Blueprint.REACH, WAYSTONE.south().east());
        for (int cx : new int[]{24, 40}) {
            b.mark(Blueprint.REACH, new BlockPos(cx, 1, 3));
            b.mark(Blueprint.REACH, new BlockPos(cx, 9, 3));
        }
    }

    /** Keeps the way through the gate, and past it, open in the ruin. */
    private static void clearGate(Blueprint b) {
        b.fill(30, 1, -4, 34, 4, 9, AIR);
        for (int x = 31; x <= 33; x++) {
            for (int z = 1; z <= 6; z++) {
                b.set(x, 5, z, AIR);
            }
        }
    }

    /** Scaffolding along the walls; {@code supplies} adds stacks of stone and timber in the yard. */
    private static void scaffolds(Blueprint b, boolean supplies) {
        int[][] spots = {{12, 0, 7}, {13, 0, 7}, {16, 0, 7}, {17, 0, 7}, {47, 0, 7}, {48, 0, 7}, {51, 0, 7}, {52, 0, 7},
                {22, -3, 9}, {23, -3, 9}, {25, -3, 9}, {26, -3, 9}, {38, -3, 9}, {39, -3, 9}, {41, -3, 9}, {42, -3, 9},
                {21, 9, 8}, {22, 9, 8}, {42, 9, 8}, {43, 9, 8}};
        BlockState scaffold = Blocks.SCAFFOLDING.defaultBlockState().setValue(ScaffoldingBlock.DISTANCE, 0);
        for (int[] s : spots) {
            b.set(s[0], 0, s[1], COBBLE);
            for (int y = 1; y <= s[2]; y++) {
                b.set(s[0], y, s[1], scaffold);
            }
        }
        if (supplies) {
            b.fill(9, 1, 8, 10, 2, 9, BRICK);
            b.set(9, 2, 8, slab(Blocks.STONE_BRICK_SLAB));
            b.fill(54, 1, 8, 56, 1, 9, LOG.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            b.fill(54, 2, 9, 56, 2, 9, LOG.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            b.set(45, 1, 8, barrel(Direction.UP));
            b.set(46, 1, 8, Blocks.CRAFTING_TABLE.defaultBlockState());
        }
    }

    // ---- The other wings, bare: what their ruins are made from and CastleRooms builds on ----

    private static Blueprint shell(CastleWing wing) {
        Blueprint b = new Blueprint();
        switch (wing) {
            case HALL -> {
                // A tall hall with a doorway front and centre, buttresses and long windows.
                hall(b, 20, 37, 44, 53, 11, true);
                for (int x : new int[]{20, 26, 38, 44}) {
                    buttress(b, x, 36, Direction.SOUTH, 8);
                }
                for (int x : new int[]{23, 29, 35, 41}) {
                    b.fill(x, 4, 37, x, 8, 37, AIR);
                }
                b.fill(30, 1, 37, 34, 4, 37, AIR);
                b.fill(31, 5, 37, 33, 5, 37, AIR);
                for (int z = 41; z <= 49; z += 4) {
                    b.fill(20, 4, z, 20, 8, z, AIR);
                    b.fill(44, 4, z, 44, 8, z, AIR);
                    pillar(b, 26, z, 10);
                    pillar(b, 38, z, 10);
                }
                b.fill(28, 1, 50, 36, 1, 52, BRICK);
                for (int x = 28; x <= 36; x++) {
                    b.set(x, 1, 49, stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH, false));
                }
                path(b, 31, 35, 33, 36);
                b.mark(Blueprint.REACH, new BlockPos(32, 1, 40));
            }
            case CHAPEL -> {
                hall(b, 49, 27, 57, 44, 8, false);
                for (int z = 30; z <= 42; z += 4) {
                    b.fill(49, 3, z, 49, 6, z, AIR);
                    b.fill(57, 3, z, 57, 6, z, AIR);
                    buttress(b, 48, z + 1, Direction.EAST, 5);
                }
                b.fill(52, 1, 27, 54, 3, 27, AIR);
                b.set(53, 4, 27, AIR);
                b.fill(52, 7, 27, 54, 9, 27, AIR);
                b.fill(52, 1, 42, 54, 1, 42, Blocks.SMOOTH_STONE.defaultBlockState());
                path(b, 52, 25, 54, 26);
                b.mark(Blueprint.REACH, new BlockPos(53, 1, 30));
            }
            case LIBRARY -> {
                hall(b, 7, 28, 15, 44, 9, false);
                b.fill(8, 5, 29, 14, 5, 43, PLANKS);
                for (int z = 31; z <= 41; z += 5) {
                    b.fill(15, 7, z, 15, 8, z, AIR);
                    b.fill(7, 2, z, 7, 3, z, AIR);
                    b.fill(7, 7, z, 7, 8, z, AIR);
                }
                b.fill(15, 1, 34, 15, 3, 35, AIR);
                path(b, 16, 34, 17, 35);
                b.mark(Blueprint.REACH, new BlockPos(13, 1, 34));
            }
            case FORGE -> {
                hall(b, 7, 13, 17, 22, 5, false);
                b.fill(17, 1, 15, 17, 4, 20, AIR);
                b.fill(17, 1, 18, 17, 4, 18, LOG);
                b.fill(8, 1, 16, 9, 12, 19, COBBLE);
                b.fill(9, 1, 17, 9, 2, 18, AIR);
                b.fill(8, 4, 17, 8, 12, 18, AIR);
                b.mark(Blueprint.REACH, new BlockPos(14, 1, 16));
            }
            case TREASURY -> {
                b.fill(49, 0, 12, 57, 0, 20, COBBLE);
                b.fill(49, 1, 12, 57, 12, 20, BRICK);
                b.fill(50, 1, 13, 56, 5, 19, AIR);
                b.fill(50, 7, 13, 56, 11, 19, AIR);
                for (int x = 48; x <= 58; x++) {
                    for (int z = 11; z <= 21; z++) {
                        if (x == 48 || x == 58 || z == 11 || z == 21) {
                            b.set(x, 12, z, BRICK);
                            b.set(x, 13, z, BRICK);
                            if (((x + z) & 1) == 0) {
                                b.set(x, 14, z, BRICK);
                            }
                        }
                    }
                }
                b.fill(49, 1, 16, 49, 3, 17, AIR);
                path(b, 47, 16, 48, 17);
                b.mark(Blueprint.REACH, new BlockPos(52, 1, 16));
            }
            default -> {
            }
        }
        return b;
    }

    /** A stone building with a plank floor and a tiled gable roof, its ridge along x or z. */
    private static void hall(Blueprint b, int x0, int z0, int x1, int z1, int height, boolean ridgeAlongX) {
        b.fill(x0, 0, z0, x1, 0, z1, COBBLE);
        b.fill(x0 + 1, 0, z0 + 1, x1 - 1, 0, z1 - 1, PLANKS);
        b.fill(x0, 1, z0, x1, height, z1, BRICK);
        b.fill(x0, 1, z0, x1, 1, z1, COBBLE);
        b.fill(x0 + 1, 1, z0 + 1, x1 - 1, height, z1 - 1, AIR);
        int a0 = ridgeAlongX ? z0 : x0, a1 = ridgeAlongX ? z1 : x1;
        int r0 = ridgeAlongX ? x0 : z0, r1 = ridgeAlongX ? x1 : z1;
        for (int i = -1; a0 + i <= a1 - i; i++) {
            int y = height + 1 + i;
            for (int r = r0 - 1; r <= r1 + 1; r++) {
                boolean end = r == r0 || r == r1;
                for (int a = a0 + i; a <= a1 - i; a++) {
                    boolean low = a == a0 + i, high = a == a1 - i;
                    BlockState state;
                    if (low && high) {
                        state = TILES;
                    } else if (low) {
                        state = stair(Blocks.DEEPSLATE_TILE_STAIRS, ridgeAlongX ? Direction.SOUTH : Direction.EAST, false);
                    } else if (high) {
                        state = stair(Blocks.DEEPSLATE_TILE_STAIRS, ridgeAlongX ? Direction.NORTH : Direction.WEST, false);
                    } else if (end && i >= 0) {
                        state = BRICK;
                    } else {
                        continue;
                    }
                    b.set(ridgeAlongX ? r : a, y, ridgeAlongX ? a : r, state);
                }
            }
        }
    }

    private static void pillar(Blueprint b, int x, int z, int top) {
        b.fill(x, 1, z, x, top, z, LOG);
    }

    private static void buttress(Blueprint b, int x, int z, Direction toWall, int top) {
        b.set(x, 0, z, COBBLE);
        b.fill(x, 1, z, x, top - 1, z, BRICK);
        b.set(x, top, z, stair(Blocks.STONE_BRICK_STAIRS, toWall, false));
    }

    // ---- Pieces ----

    /** Maps a spot along a wall and its depth (0 outside, 1 to 3 the wall, 4 inside) to local coordinates. */
    private interface Along {
        BlockPos at(int along, int depth);
    }

    /** A stretch of curtain wall: 8 high, 3 thick, with a walk on top, a jutting parapet and buttresses. */
    private static void wallRun(Blueprint b, int from, int to, Along along, Direction inward) {
        for (int a = from; a <= to; a++) {
            for (int d = 1; d <= 3; d++) {
                BlockPos p = along.at(a, d);
                b.set(p, COBBLE);
                b.fill(p.getX(), 1, p.getZ(), p.getX(), 8, p.getZ(), BRICK);
                b.set(p.above(1), COBBLE);
            }
            BlockPos out = along.at(a, 0);
            b.set(out.above(8), stair(Blocks.STONE_BRICK_STAIRS, inward, true));
            b.set(out.above(9), BRICK);
            if (Math.floorMod(a, 4) < 2) {
                b.set(out.above(10), BRICK);
            }
            b.set(along.at(a, 1).above(5), BAND);
            if (Math.floorMod(a - from, 5) == 2) {
                b.set(out, COBBLE);
                b.fill(out.getX(), 1, out.getZ(), out.getX(), 6, out.getZ(), BRICK);
                b.set(out.above(1), COBBLE);
                b.set(out.above(7), stair(Blocks.STONE_BRICK_STAIRS, inward, false));
            }
        }
    }

    /** Whether a spot is in the eight-sided shape of this radius. */
    private static boolean octagon(int dx, int dz, int r) {
        return Math.abs(dx) <= r && Math.abs(dz) <= r && Math.abs(dx) + Math.abs(dz) <= r + r / 2;
    }

    private static boolean octagonEdge(int dx, int dz, int r) {
        if (!octagon(dx, dz, r)) {
            return false;
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (!octagon(dx + x, dz + z, r)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** An eight-sided tower, 9 across, hollow, with plank floors at the given heights and a stone top. */
    private static void tower(Blueprint b, int cx, int cz, int top, int... floors) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (!octagon(dx, dz, 4)) {
                    continue;
                }
                int x = cx + dx, z = cz + dz;
                b.set(x, 0, z, COBBLE);
                if (octagonEdge(dx, dz, 4)) {
                    b.fill(x, 1, z, x, top, z, BRICK);
                    b.set(x, 1, z, COBBLE);
                    b.set(x, 2, z, COBBLE);
                    b.set(x, 8, z, BAND);
                } else {
                    b.fill(x, 1, z, x, top - 1, z, AIR);
                    b.set(x, 0, z, PLANKS);
                    for (int floor : floors) {
                        b.set(x, floor, z, PLANKS);
                    }
                    b.set(x, top, z, BRICK);
                }
            }
        }
    }

    /** An open top: a parapet jutting out on upside-down stairs. */
    private static void battlement(Blueprint b, int cx, int cz, int top) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (octagon(dx, dz, 5) && !octagon(dx, dz, 4)) {
                    int x = cx + dx, z = cz + dz;
                    corbel(b, dx, dz, 5, x, top - 1, z);
                    b.set(x, top, z, BRICK);
                    b.set(x, top + 1, z, BRICK);
                    if (((dx + dz) & 1) == 0) {
                        b.set(x, top + 2, z, BRICK);
                    }
                }
            }
        }
    }

    private static void corbel(Blueprint b, int dx, int dz, int r, int x, int y, int z) {
        Direction in = inward(dx, dz, r);
        if (in != null) {
            b.set(x, y, z, stair(Blocks.STONE_BRICK_STAIRS, in, true));
        }
    }

    /** The way to the middle from a straight side of the eight-sided shape, or null on the slanted sides. */
    private static Direction inward(int dx, int dz, int r) {
        if (Math.abs(dz) == r) {
            return dz < 0 ? Direction.SOUTH : Direction.NORTH;
        }
        if (Math.abs(dx) == r) {
            return dx < 0 ? Direction.EAST : Direction.WEST;
        }
        return null;
    }

    /** A steep tiled roof with a point, its eaves jutting out at {@code y}. */
    private static void spire(Blueprint b, int cx, int cz, int y) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (octagon(dx, dz, 5) && !octagon(dx, dz, 4)) {
                    corbel(b, dx, dz, 5, cx + dx, y - 1, cz + dz);
                }
            }
        }
        int at = y;
        for (int r = 5; r >= 1; r--) {
            for (int step = r == 5 ? 1 : 0; step < 2; step++, at++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (!octagonEdge(dx, dz, r)) {
                            continue;
                        }
                        Direction in = inward(dx, dz, r);
                        boolean slope = step == 1 && in != null;
                        b.set(cx + dx, at, cz + dz, slope ? stair(Blocks.DEEPSLATE_TILE_STAIRS, in, false) : TILES);
                    }
                }
            }
        }
        b.set(cx, at, cz, TILES);
        b.set(cx, at + 1, cz, Blocks.COBBLED_DEEPSLATE_WALL.defaultBlockState());
        b.set(cx, at + 2, cz, Blocks.LIGHTNING_ROD.defaultBlockState());
    }

    private static void slits(Blueprint b, int cx, int z, int y) {
        for (int x : new int[]{cx - 1, cx + 1}) {
            b.fill(x, y, z, x, y + 1, z, BARS);
        }
    }

    private static void opening(Blueprint b, int x, int y, int z) {
        b.fill(x, y, z, x, y + 1, z, AIR);
    }

    private static void towerDoor(Blueprint b, int x, int z, Direction out, boolean door) {
        if (!door) {
            opening(b, x, 1, z);
            return;
        }
        BlockState state = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, out.getOpposite());
        b.set(x, 1, z, state);
        b.set(x, 2, z, state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** A ladder from the ground up through every floor to {@code top}. */
    static void ladder(Blueprint b, int x, int z, Direction facing, int top) {
        for (int y = 1; y <= top; y++) {
            b.set(x, y, z, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing));
        }
    }

    private static void path(Blueprint b, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                float n = hash(x, 0, z, 91);
                b.set(x, 0, z, (n < 0.45f ? Blocks.GRAVEL : n < 0.75f ? Blocks.COBBLESTONE : n < 0.9f ? Blocks.ANDESITE : Blocks.COARSE_DIRT)
                        .defaultBlockState());
            }
        }
    }

    private static void well(Blueprint b, int cx, int cz) {
        b.fill(cx - 2, -1, cz - 2, cx + 2, -1, cz + 2, COBBLE);
        b.fill(cx - 2, 0, cz - 2, cx + 2, 0, cz + 2, COBBLE);
        b.fill(cx - 1, 1, cz - 1, cx + 1, 1, cz + 1, Blocks.COBBLESTONE_WALL.defaultBlockState());
        b.set(cx, 0, cz, Blocks.WATER.defaultBlockState());
        b.set(cx, 1, cz, AIR);
        for (int dx = -1; dx <= 1; dx += 2) {
            for (int dz = -1; dz <= 1; dz += 2) {
                b.fill(cx + dx, 2, cz + dz, cx + dx, 3, cz + dz, FENCE);
            }
        }
        roof3(b, cx, 4, cz);
    }

    private static void roof3(Blueprint b, int cx, int y, int cz) {
        for (int dz = -1; dz <= 1; dz++) {
            b.set(cx - 1, y, cz + dz, stair(Blocks.SPRUCE_STAIRS, Direction.EAST, false));
            b.set(cx, y, cz + dz, PLANKS);
            b.set(cx + 1, y, cz + dz, stair(Blocks.SPRUCE_STAIRS, Direction.WEST, false));
            b.set(cx, y + 1, cz + dz, slab(Blocks.SPRUCE_SLAB));
        }
    }

    /** The steward's canopy: four posts, a cloth roof and a lantern. */
    private static void canopy(Blueprint b, int cx, int cz) {
        b.fill(cx - 2, 0, cz - 2, cx + 2, 0, cz + 2, PLANKS);
        for (int dx = -2; dx <= 2; dx += 4) {
            for (int dz = -2; dz <= 2; dz += 4) {
                b.fill(cx + dx, 1, cz + dz, cx + dx, 3, cz + dz, FENCE);
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                b.set(cx + dx, 4, cz + dz, ((dx & 1) == 0 ? Blocks.RED_WOOL : Blocks.WHITE_WOOL).defaultBlockState());
            }
        }
        b.set(cx, 3, cz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        b.set(cx - 1, 1, cz, barrel(Direction.UP));
        b.set(cx + 1, 1, cz, Blocks.LECTERN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
    }

    private static void bed(Blueprint b, int x, int z, Direction head) {
        BlockState foot = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, head);
        BlockPos h = new BlockPos(x, 1, z);
        b.set(h, foot.setValue(BedBlock.PART, BedPart.HEAD));
        b.set(h.relative(head.getOpposite()), foot.setValue(BedBlock.PART, BedPart.FOOT));
    }

    static BlockState barrel(Direction facing) {
        return Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing);
    }

    static BlockState stair(Block block, Direction facing, boolean upsideDown) {
        return block.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, upsideDown ? Half.TOP : Half.BOTTOM);
    }

    static BlockState slab(Block block) {
        return block.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    }

    // ---- Ruin ----

    /**
     * Turns a build into a ruin: everything above a ragged line between {@code low} and
     * {@code high} is gone, along with anything left hanging in the air; the stone that stays is
     * mossy and cracked. {@code litter} adds rubble at the foot of the walls, cobwebs and moss.
     */
    static void ruin(Blueprint b, int seed, int low, int high, boolean litter) {
        Map<BlockPos, BlockState> kept = new LinkedHashMap<>();
        for (Map.Entry<BlockPos, BlockState> e : b.blocks().entrySet()) {
            BlockPos p = e.getKey();
            BlockState state = e.getValue();
            float cut = low + (high - low) * noise(p.getX(), p.getZ(), 7, seed) + 2.5f * noise(p.getX(), p.getZ(), 2, seed + 1) - 1;
            if (p.getY() > 1 && p.getY() > cut && !state.isAir()) {
                continue;
            }
            kept.put(p, state);
        }
        // Keep only what still stands on something.
        Set<BlockPos> held = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        kept.forEach((p, state) -> {
            if (p.getY() <= 1 && !state.isAir() && held.add(p)) {
                queue.add(p);
            }
        });
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos n = p.relative(dir);
                BlockState state = kept.get(n);
                if (state != null && !state.isAir() && held.add(n)) {
                    queue.add(n);
                }
            }
        }
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        kept.forEach((p, state) -> {
            if (state.isAir() || held.contains(p)) {
                out.put(p, aged(state, hash(p.getX(), p.getY(), p.getZ(), seed)));
            }
        });
        // A ladder needs the wall behind it and the rung below.
        List<BlockPos> loose = new ArrayList<>();
        out.forEach((p, state) -> {
            if (state.getBlock() instanceof LadderBlock) {
                BlockState wall = out.get(p.relative(state.getValue(LadderBlock.FACING).getOpposite()));
                if (wall == null || !wall.isSolid()) {
                    loose.add(p);
                }
            }
        });
        loose.forEach(p -> out.put(p, AIR));
        if (litter) {
            litter(out, seed);
        }
        b.blocks().clear();
        b.blocks().putAll(out);
    }

    private static BlockState aged(BlockState state, float n) {
        if (state.is(Blocks.STONE_BRICKS) || state.is(Blocks.POLISHED_ANDESITE)) {
            return n < 0.3f ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : n < 0.5f ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                    : n < 0.58f ? COBBLE : n < 0.63f ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : BRICK;
        }
        if (state.is(Blocks.COBBLESTONE)) {
            return n < 0.45f ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : state;
        }
        if (state.is(Blocks.STONE_BRICK_STAIRS) && n < 0.4f) {
            return Blocks.MOSSY_STONE_BRICK_STAIRS.withPropertiesOf(state);
        }
        if (state.is(Blocks.SPRUCE_PLANKS)) {
            return n < 0.25f ? Blocks.COARSE_DIRT.defaultBlockState() : n < 0.4f ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : state;
        }
        return state;
    }

    private static void litter(Map<BlockPos, BlockState> out, int seed) {
        Map<BlockPos, BlockState> add = new LinkedHashMap<>();
        out.forEach((p, state) -> {
            BlockState above = out.get(p.above());
            if (!state.isSolid() || above != null && !above.isAir()) {
                return;
            }
            float n = hash(p.getX(), p.getY(), p.getZ(), seed + 5);
            if (p.getY() == 0) {
                // Rubble gathers beside what still stands; loose slabs go anywhere.
                boolean byWall = false;
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    BlockState side = out.get(p.above().relative(dir));
                    byWall |= side != null && side.isSolid();
                }
                if (byWall && n < 0.3f) {
                    add.put(p.above(), n < 0.1f ? COBBLE : n < 0.17f ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                            : n < 0.24f ? slab(Blocks.MOSSY_STONE_BRICK_SLAB) : slab(Blocks.COBBLESTONE_SLAB));
                } else if (byWall && n > 0.96f) {
                    add.put(p.above(), Blocks.COBWEB.defaultBlockState());
                } else if (n > 0.6f && n < 0.68f) {
                    add.put(p.above(), slab(Blocks.COBBLESTONE_SLAB));
                }
            } else if (p.getY() > 1 && n < 0.18f && state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) {
                add.put(p.above(), Blocks.MOSS_CARPET.defaultBlockState());
            }
        });
        out.putAll(add);
    }

    /** Smooth noise, 0 to 1, with features about {@code size} blocks across. */
    private static float noise(int x, int z, int size, int seed) {
        int x0 = Math.floorDiv(x, size), z0 = Math.floorDiv(z, size);
        float fx = smooth(Math.floorMod(x, size) / (float) size), fz = smooth(Math.floorMod(z, size) / (float) size);
        float a = hash(x0, 0, z0, seed), b = hash(x0 + 1, 0, z0, seed), c = hash(x0, 0, z0 + 1, seed), d = hash(x0 + 1, 0, z0 + 1, seed);
        float top = a + (b - a) * fx, bottom = c + (d - c) * fx;
        return top + (bottom - top) * fz;
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    /** A fixed random number from 0 to 1 for a spot. */
    private static float hash(int x, int y, int z, int seed) {
        long h = x * 341873128712L + y * 914813758123L + z * 132897987541L + seed * 42317861L;
        h = (h ^ h >>> 33) * 0xff51afd7ed558ccdL;
        h = (h ^ h >>> 33) * 0xc4ceb9fe1a85ec53L;
        h ^= h >>> 33;
        return (h >>> 40) / (float) (1 << 24);
    }
}
