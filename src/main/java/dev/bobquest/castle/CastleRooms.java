package dev.bobquest.castle;

import java.util.List;
import java.util.Map;

import dev.bobquest.blessing.Blessing;
import dev.bobquest.blessing.ShrineBlock;
import dev.bobquest.registry.ModBlocks;
import dev.bobquest.structure.gen.Blueprint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StonecutterBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The wings behind the gatehouse as they're restored. {@link CastleBuilds} has their bare shells
 * (what the ruins are made from); this adds what rebuilding ({@link #raise}) and fitting out
 * ({@link #fit}) put in, and the furniture slots' spots, in the same coordinates.
 */
public final class CastleRooms {
    /** Campfires in the hall (the first two have cooking pots over them) and the forge. */
    public static final List<BlockPos> HEARTHS = List.of(new BlockPos(43, 1, 43), new BlockPos(43, 1, 47),
            new BlockPos(21, 1, 43), new BlockPos(21, 1, 47), new BlockPos(9, 1, 17), new BlockPos(9, 1, 18));
    /** The chapel's altars. */
    public static final Map<BlockPos, Blessing> ALTARS = Map.of(
            new BlockPos(50, 1, 32), Blessing.STONE, new BlockPos(50, 1, 36), Blessing.WARD, new BlockPos(50, 1, 40), Blessing.HEARTH,
            new BlockPos(56, 1, 32), Blessing.NIGHT, new BlockPos(56, 1, 36), Blessing.WIND, new BlockPos(56, 1, 40), Blessing.HUNT);
    public static final BlockPos ENCHANTING_TABLE = new BlockPos(11, 1, 41);
    public static final BlockPos MASTER_ANVIL = new BlockPos(12, 1, 16);
    public static final BlockPos ANVIL = new BlockPos(12, 1, 19);
    public static final BlockPos VAULT = new BlockPos(56, 1, 16);
    public static final BlockPos EXCHANGE = new BlockPos(53, 1, 13);

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState BRICK = Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState BAND = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState LOG = Blocks.SPRUCE_LOG.defaultBlockState();
    private static final BlockState BEAM_X = LOG.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
    private static final BlockState BEAM_Z = LOG.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
    private static final BlockState FENCE = Blocks.SPRUCE_FENCE.defaultBlockState();
    private static final BlockState GLASS = Blocks.GLASS_PANE.defaultBlockState();
    private static final BlockState BARS = Blocks.IRON_BARS.defaultBlockState();
    private static final BlockState SHELF = Blocks.BOOKSHELF.defaultBlockState();
    private static final BlockState CHAIN = Blocks.CHAIN.defaultBlockState();
    private static final BlockState LANTERN = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    private static final BlockState TABLE = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);

    private CastleRooms() {
    }

    // ---- Rebuilt: whole walls, roofs and floors ----

    static void raise(CastleWing wing, Blueprint b) {
        switch (wing) {
            case HALL -> {
                for (int x : new int[]{26, 32, 38}) {
                    b.fill(x, 11, 38, x, 11, 52, BEAM_Z);
                }
                // A chimney outside each hearth.
                for (int x : new int[]{19, 45}) {
                    for (int z : new int[]{43, 47}) {
                        b.set(x, 0, z, Blocks.COBBLESTONE.defaultBlockState());
                        b.fill(x, 1, z, x, 20, z, BRICK);
                        b.set(x, 21, z, Blocks.COBBLESTONE_WALL.defaultBlockState());
                    }
                }
                b.set(30, 4, 37, CastleBuilds.stair(Blocks.STONE_BRICK_STAIRS, Direction.WEST, true));
                b.set(34, 4, 37, CastleBuilds.stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST, true));
                b.fill(28, 10, 37, 36, 10, 37, BAND);
            }
            case CHAPEL -> {
                for (int z : new int[]{32, 40}) {
                    b.fill(50, 8, z, 56, 8, z, BEAM_X);
                }
                // The bell cote over the door.
                b.fill(52, 12, 27, 54, 14, 29, BRICK);
                b.fill(52, 15, 27, 54, 15, 29, BAND);
                for (int x : new int[]{52, 54}) {
                    for (int z : new int[]{27, 29}) {
                        b.fill(x, 16, z, x, 17, z, BRICK);
                    }
                }
                for (int x = 52; x <= 54; x++) {
                    b.set(x, 18, 27, CastleBuilds.stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH, false));
                    b.set(x, 18, 28, Blocks.DEEPSLATE_TILES.defaultBlockState());
                    b.set(x, 18, 29, CastleBuilds.stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH, false));
                }
                b.set(53, 19, 28, Blocks.COBBLED_DEEPSLATE_WALL.defaultBlockState());
                b.set(53, 20, 28, Blocks.LIGHTNING_ROD.defaultBlockState());
            }
            case LIBRARY -> {
                for (int z : new int[]{33, 39}) {
                    b.fill(8, 9, z, 14, 9, z, BEAM_X);
                }
                // The stair up, along the north wall, with a rail round the hole in the floor.
                for (int i = 0; i < 5; i++) {
                    if (i > 0) {
                        b.fill(9 + i, 1, 29, 9 + i, i, 29, BRICK);
                    }
                    b.set(9 + i, 5, 29, AIR);
                    b.set(9 + i, 1 + i, 29, CastleBuilds.stair(Blocks.SPRUCE_STAIRS, Direction.EAST, false));
                }
                b.fill(8, 6, 30, 12, 6, 30, FENCE);
                b.mark(Blueprint.REACH, new BlockPos(11, 6, 35));
            }
            case FORGE -> {
                for (int z : new int[]{15, 20}) {
                    b.fill(8, 5, z, 16, 5, z, BEAM_X);
                }
                b.fill(17, 5, 15, 17, 5, 20, BEAM_Z);
                b.fill(8, 13, 16, 9, 13, 19, BRICK);
                b.fill(8, 13, 17, 8, 13, 18, AIR);
            }
            case TREASURY -> {
                CastleBuilds.ladder(b, 56, 13, Direction.WEST, 12);
                for (int x = 48; x <= 58; x++) {
                    for (int z = 11; z <= 21; z++) {
                        Direction in = z == 11 ? Direction.SOUTH : z == 21 ? Direction.NORTH
                                : x == 48 ? Direction.EAST : x == 58 ? Direction.WEST : null;
                        if (in != null) {
                            b.set(x, 11, z, CastleBuilds.stair(Blocks.STONE_BRICK_STAIRS, in, true));
                        }
                    }
                }
                b.fill(49, 6, 12, 57, 6, 12, BAND);
                b.fill(49, 6, 20, 57, 6, 20, BAND);
                b.fill(49, 6, 12, 49, 6, 20, BAND);
                b.fill(57, 6, 12, 57, 6, 20, BAND);
                for (int x : new int[]{51, 55}) {
                    b.fill(x, 8, 12, x, 9, 12, BARS);
                    b.fill(x, 8, 20, x, 9, 20, BARS);
                }
                for (int z : new int[]{14, 18}) {
                    b.fill(49, 8, z, 49, 9, z, BARS);
                }
                b.fill(57, 8, 16, 57, 9, 16, BARS);
                b.mark(Blueprint.REACH, new BlockPos(52, 7, 16));
                b.mark(Blueprint.REACH, new BlockPos(52, 13, 16));
            }
            default -> {
            }
        }
    }

    /** While it waits to be fitted out: scaffolding outside and building supplies inside. */
    static void supplies(CastleWing wing, Blueprint b) {
        // x, z and height.
        int[][] spots = switch (wing) {
            case HALL -> new int[][]{{22, 36, 8}, {23, 36, 8}, {24, 36, 8}, {40, 36, 8}, {41, 36, 8}, {42, 36, 8}};
            case CHAPEL -> new int[][]{{48, 28, 6}, {48, 29, 6}, {50, 26, 7}, {51, 26, 7}};
            case LIBRARY -> new int[][]{{16, 30, 7}, {16, 31, 7}, {16, 38, 7}, {16, 39, 7}};
            case FORGE -> new int[][]{{10, 23, 4}, {11, 23, 4}, {12, 23, 4}};
            case TREASURY -> new int[][]{{48, 13, 9}, {48, 14, 9}, {51, 21, 9}, {52, 21, 9}};
            default -> new int[0][];
        };
        BlockState scaffold = Blocks.SCAFFOLDING.defaultBlockState().setValue(ScaffoldingBlock.DISTANCE, 0);
        for (int[] s : spots) {
            b.fill(s[0], 1, s[1], s[0], s[2], s[1], scaffold);
        }
        BlockPos pile = switch (wing) {
            case HALL -> new BlockPos(22, 1, 50);
            case CHAPEL -> new BlockPos(50, 1, 40);
            case LIBRARY -> new BlockPos(8, 1, 40);
            case FORGE -> new BlockPos(13, 1, 20);
            default -> new BlockPos(50, 1, 18);
        };
        int x = pile.getX(), z = pile.getZ();
        b.fill(x, 1, z, x + 1, 1, z + 1, BRICK);
        b.set(x, 2, z + 1, BRICK);
        b.set(x + 1, 2, z + 1, CastleBuilds.slab(Blocks.STONE_BRICK_SLAB));
        b.set(x + 2, 1, z + 1, CastleBuilds.barrel(Direction.UP));
    }

    // ---- Fitted out ----

    static void fit(CastleWing wing, Blueprint b) {
        switch (wing) {
            case HALL -> hall(b);
            case CHAPEL -> chapel(b);
            case LIBRARY -> library(b);
            case FORGE -> forge(b);
            case TREASURY -> treasury(b);
            default -> {
            }
        }
    }

    private static void hall(Blueprint b) {
        for (int x : new int[]{23, 29, 35, 41}) {
            b.fill(x, 4, 37, x, 8, 37, GLASS);
        }
        for (int z = 41; z <= 49; z += 4) {
            b.fill(20, 4, z, 20, 8, z, GLASS);
            b.fill(44, 4, z, 44, 8, z, GLASS);
        }
        // Hearths between the side windows; the east ones cook.
        for (int x : new int[]{21, 43}) {
            for (int z : new int[]{43, 47}) {
                b.fill(x, 1, z - 1, x, 2, z + 1, BRICK);
                b.fill(x, 3, z - 1, x, 3, z + 1, BAND);
                b.fill(x, 4, z, x, 11, z, BRICK);
                b.set(x, 1, z, campfire(x == 21 ? Direction.EAST : Direction.WEST));
                b.set(x, 2, z, x == 43 ? ModBlocks.COOKING_POT.get().defaultBlockState() : AIR);
                b.mark(Blueprint.REACH, new BlockPos(x == 21 ? 22 : 42, 1, z));
            }
        }
        // Two long tables with benches, and the high table on the dais.
        for (int x : new int[]{28, 36}) {
            b.fill(x, 1, 40, x, 1, 47, TABLE);
            for (int z = 40; z <= 47; z++) {
                b.set(x - 1, 1, z, CastleBuilds.stair(Blocks.SPRUCE_STAIRS, Direction.WEST, false));
                b.set(x + 1, 1, z, CastleBuilds.stair(Blocks.SPRUCE_STAIRS, Direction.EAST, false));
            }
            for (int z : new int[]{41, 44, 46}) {
                b.set(x, 2, z, candles(Blocks.CANDLE, 1 + z % 3));
            }
        }
        b.fill(30, 2, 51, 34, 2, 51, TABLE);
        b.set(30, 3, 51, candles(Blocks.CANDLE, 3));
        b.set(34, 3, 51, candles(Blocks.CANDLE, 3));
        for (int x = 30; x <= 34; x++) {
            b.set(x, 2, 52, CastleBuilds.stair(x == 32 ? Blocks.DARK_OAK_STAIRS : Blocks.SPRUCE_STAIRS, Direction.SOUTH, false));
        }
        // Stores and a kitchen corner by the door.
        b.set(22, 1, 38, CastleBuilds.barrel(Direction.UP));
        b.set(21, 1, 38, CastleBuilds.barrel(Direction.SOUTH));
        b.set(21, 2, 38, CastleBuilds.barrel(Direction.UP));
        b.set(43, 1, 38, CastleBuilds.barrel(Direction.UP));
        b.set(42, 1, 38, Blocks.SMOKER.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.SOUTH));
        b.set(41, 1, 38, Blocks.CRAFTING_TABLE.defaultBlockState());
        // Two chandeliers from the middle beam.
        for (int z : new int[]{42, 48}) {
            b.fill(32, 9, z, 32, 10, z, CHAIN);
            b.set(32, 8, z, FENCE);
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos arm = new BlockPos(32, 8, z).relative(dir);
                b.set(arm, FENCE);
                b.set(arm.below(), LANTERN);
            }
        }
        b.mark(Blueprint.REACH, new BlockPos(32, 2, 50));
    }

    private static void chapel(Blueprint b) {
        b.set(53, 17, 28, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING));
        // Pews either side of the aisle, leaving the rows by the altars free. They face the high altar.
        for (int z : new int[]{30, 34, 38}) {
            for (int x : new int[]{51, 52, 54, 55}) {
                b.set(x, 1, z, CastleBuilds.stair(Blocks.SPRUCE_STAIRS, Direction.NORTH, false));
            }
        }
        b.fill(53, 1, 28, 53, 1, 41, Blocks.LIGHT_GRAY_CARPET.defaultBlockState());
        ALTARS.forEach((p, blessing) -> {
            b.set(p.below(), BAND);
            b.set(p, ModBlocks.SHRINE.get().defaultBlockState().setValue(ShrineBlock.BLESSING, blessing));
            b.mark(Blueprint.REACH, p.relative(p.getX() < 53 ? Direction.EAST : Direction.WEST));
        });
        b.set(52, 2, 42, candles(Blocks.WHITE_CANDLE, 3));
        b.set(53, 2, 42, candles(Blocks.WHITE_CANDLE, 4));
        b.set(54, 2, 42, candles(Blocks.WHITE_CANDLE, 3));
        b.fill(52, 1, 43, 54, 4, 43, Blocks.QUARTZ_PILLAR.defaultBlockState());
        b.fill(52, 5, 43, 54, 5, 43, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
        for (int z : new int[]{32, 40}) {
            for (int x : new int[]{51, 55}) {
                b.set(x, 7, z, CHAIN);
                b.set(x, 6, z, LANTERN);
            }
        }
    }

    private static void library(Blueprint b) {
        for (int z = 31; z <= 41; z += 5) {
            b.fill(15, 7, z, 15, 8, z, GLASS);
            b.fill(7, 2, z, 7, 3, z, GLASS);
            b.fill(7, 7, z, 7, 8, z, GLASS);
        }
        doors(b, new BlockPos(15, 1, 35), new BlockPos(15, 1, 34), Direction.WEST);
        b.fill(15, 3, 34, 15, 3, 35, GLASS);

        // Downstairs: the enchanting table in its ring of shelves, and shelves between the windows.
        b.set(ENCHANTING_TABLE, Blocks.ENCHANTING_TABLE.defaultBlockState());
        b.fill(8, 1, 43, 14, 3, 43, SHELF);
        b.fill(9, 1, 41, 9, 2, 42, SHELF);
        b.fill(13, 1, 41, 13, 2, 42, SHELF);
        b.set(9, 3, 42, candles(Blocks.CANDLE, 3));
        b.set(13, 3, 42, candles(Blocks.CANDLE, 2));
        b.fill(8, 1, 32, 8, 4, 35, SHELF);
        b.fill(8, 1, 37, 8, 4, 39, SHELF);
        b.fill(14, 1, 37, 14, 4, 40, SHELF);
        b.fill(14, 1, 31, 14, 4, 32, SHELF);
        b.set(11, 4, 33, LANTERN);
        b.set(11, 4, 38, LANTERN);
        b.mark(Blueprint.REACH, ENCHANTING_TABLE.north());

        // Upstairs: reading tables and more shelves.
        b.fill(8, 6, 43, 14, 8, 43, SHELF);
        for (int x : new int[]{8, 14}) {
            b.fill(x, 6, 32, x, 8, 34, SHELF);
            b.fill(x, 6, 37, x, 8, 39, SHELF);
        }
        for (int z : new int[]{33, 37}) {
            b.fill(11, 6, z, 11, 6, z + 1, TABLE);
            for (int side = 0; side <= 1; side++) {
                b.set(10, 6, z + side, CastleBuilds.stair(Blocks.SPRUCE_STAIRS, Direction.WEST, false));
                b.set(12, 6, z + side, CastleBuilds.stair(Blocks.SPRUCE_STAIRS, Direction.EAST, false));
            }
            b.set(11, 7, z, candles(Blocks.CANDLE, 2));
        }
        b.set(11, 6, 41, Blocks.LECTERN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        b.set(9, 6, 42, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
        b.set(13, 6, 42, CastleBuilds.barrel(Direction.UP));
        for (int z : new int[]{33, 39}) {
            b.set(10, 8, z, LANTERN);
            b.set(12, 8, z, LANTERN);
        }
        b.mark(Blueprint.REACH, new BlockPos(11, 6, 40));
    }

    private static void forge(Blueprint b) {
        BlockState blast = Blocks.BLAST_FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.EAST);
        for (int z : new int[]{17, 18}) {
            b.set(9, 1, z, campfire(Direction.EAST));
        }
        for (int z : new int[]{16, 19}) {
            b.fill(9, 1, z, 9, 2, z, blast);
        }
        b.set(MASTER_ANVIL.below(), BAND);
        b.set(MASTER_ANVIL, ModBlocks.MASTER_ANVIL.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
        b.set(ANVIL.below(), BAND);
        b.set(ANVIL, Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.EAST));
        b.set(8, 1, 14, CastleBuilds.barrel(Direction.SOUTH));
        b.set(8, 2, 14, CastleBuilds.barrel(Direction.SOUTH));
        b.set(9, 1, 14, CastleBuilds.barrel(Direction.UP));
        b.set(11, 1, 14, Blocks.SMITHING_TABLE.defaultBlockState());
        b.set(12, 1, 14, Blocks.STONECUTTER.defaultBlockState().setValue(StonecutterBlock.FACING, Direction.SOUTH));
        b.set(13, 1, 14, Blocks.CRAFTING_TABLE.defaultBlockState());
        b.fill(15, 1, 14, 16, 1, 14, Blocks.COAL_BLOCK.defaultBlockState());
        b.set(16, 2, 14, Blocks.COAL_BLOCK.defaultBlockState());
        b.set(11, 1, 21, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        b.set(13, 1, 21, Blocks.GRINDSTONE.defaultBlockState().setValue(GrindstoneBlock.FACE, AttachFace.FLOOR)
                .setValue(GrindstoneBlock.FACING, Direction.NORTH));
        b.set(15, 1, 21, CastleBuilds.barrel(Direction.NORTH));
        b.set(16, 1, 21, CastleBuilds.barrel(Direction.UP));
        b.set(16, 2, 21, CastleBuilds.barrel(Direction.UP));
        b.mark(Blueprint.REACH, MASTER_ANVIL.north());
        b.mark(Blueprint.REACH, ANVIL.south());
    }

    private static void treasury(Blueprint b) {
        doors(b, new BlockPos(49, 1, 16), new BlockPos(49, 1, 17), Direction.EAST);
        b.fill(49, 3, 16, 49, 3, 17, BAND);

        // Downstairs: the exchange in its counter, the vault at the back and treasure behind bars.
        b.fill(51, 1, 13, 55, 1, 13, TABLE);
        b.set(EXCHANGE, ModBlocks.EXCHANGE.get().defaultBlockState());
        b.set(51, 2, 13, candles(Blocks.CANDLE, 3));
        b.set(VAULT, ModBlocks.CASTLE_VAULT.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.WEST));
        b.set(VAULT.above(), BAND);
        b.set(56, 1, 15, Blocks.IRON_BLOCK.defaultBlockState());
        b.set(56, 2, 15, BAND);
        b.fill(54, 1, 18, 54, 3, 19, BARS);
        b.fill(54, 1, 17, 56, 3, 17, BARS);
        b.fill(50, 1, 19, 51, 1, 19, CastleBuilds.barrel(Direction.UP));
        b.set(50, 2, 19, CastleBuilds.barrel(Direction.EAST));
        b.set(52, 5, 16, LANTERN);

        // Upstairs: the counting room.
        b.fill(50, 7, 15, 50, 8, 17, SHELF);
        b.fill(52, 7, 18, 54, 7, 18, TABLE);
        b.set(53, 7, 19, CastleBuilds.stair(Blocks.SPRUCE_STAIRS, Direction.SOUTH, false));
        b.set(52, 8, 18, candles(Blocks.CANDLE, 4));
        b.fill(50, 7, 13, 51, 7, 13, CastleBuilds.barrel(Direction.UP));
        b.set(53, 11, 16, CHAIN);
        b.set(53, 10, 16, LANTERN);
        b.mark(Blueprint.REACH, VAULT.west());
        b.mark(Blueprint.REACH, EXCHANGE.south());
    }

    // ---- Furniture slots ----

    /** The blocks of a furniture slot of one of these wings; {@code state} is the chosen option's block. */
    static void decor(CastleDecor slot, BlockState state, Map<BlockPos, BlockState> out) {
        switch (slot) {
            case HALL_BANNERS -> {
                out.put(new BlockPos(32, 9, 36), banner(state, Direction.NORTH));
                for (int x : new int[]{29, 32, 35}) {
                    out.put(new BlockPos(x, 6, 52), banner(state, Direction.NORTH));
                }
                for (int x : new int[]{25, 27, 37, 39}) {
                    out.put(new BlockPos(x, 7, 38), banner(state, Direction.SOUTH));
                }
                for (int z : new int[]{43, 47}) {
                    out.put(new BlockPos(22, 7, z), banner(state, Direction.EAST));
                    out.put(new BlockPos(42, 7, z), banner(state, Direction.WEST));
                }
            }
            case HALL_CARPET -> {
                fill(out, 31, 1, 38, 33, 1, 48, state);
                fill(out, 29, 2, 50, 35, 2, 50, state);
            }
            case CHAPEL_GLASS -> {
                for (int z = 30; z <= 42; z += 4) {
                    fill(out, 49, 3, z, 49, 6, z, state);
                    fill(out, 57, 3, z, 57, 6, z, state);
                }
                fill(out, 52, 7, 27, 54, 9, 27, state);
            }
            case LIBRARY_CARPET -> {
                fill(out, 10, 1, 31, 12, 1, 38, state);
                fill(out, 13, 1, 34, 13, 1, 35, state);
            }
            case FORGE_LIGHTS -> {
                for (int z : new int[]{15, 20}) {
                    for (int x : new int[]{11, 14}) {
                        out.put(new BlockPos(x, 4, z), state.setValue(LanternBlock.HANGING, true));
                    }
                }
            }
            case TREASURE -> {
                fill(out, 55, 1, 18, 56, 1, 19, state);
                fill(out, 55, 2, 19, 56, 2, 19, state);
                out.put(new BlockPos(56, 3, 19), state);
            }
            default -> throw new IllegalArgumentException(slot + " isn't in these wings");
        }
    }

    // ---- Pieces ----

    private static void fill(Map<BlockPos, BlockState> out, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (BlockPos p : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
            out.put(p.immutable(), state);
        }
    }

    private static BlockState banner(BlockState state, Direction facing) {
        return state.setValue(WallBannerBlock.FACING, facing);
    }

    private static BlockState campfire(Direction facing) {
        return Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.FACING, facing);
    }

    private static BlockState candles(Block kind, int count) {
        return kind.defaultBlockState().setValue(CandleBlock.CANDLES, count).setValue(CandleBlock.LIT, true);
    }

    /** A double door you walk through towards {@code in}, its halves at your left and right. */
    private static void doors(Blueprint b, BlockPos left, BlockPos right, Direction in) {
        BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, in);
        BlockState l = door.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT), r = door.setValue(DoorBlock.HINGE, DoorHingeSide.RIGHT);
        b.set(left, l);
        b.set(left.above(), l.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        b.set(right, r);
        b.set(right.above(), r.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }
}
