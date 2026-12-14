package dev.bobquest.structure.gen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Timber-framed houses: a stone footing, walls of planks, plaster or stone between log posts,
 * a gabled roof along the longer side with a one-block overhang, windows in a steady rhythm,
 * and furnished rooms. Upper stories are reached by a ladder in the back corner.
 *
 * <p>Layout in local coordinates: the footprint is {@code 0..w-1} by {@code 0..d-1}, the front
 * wall is {@code z = 0} with the door in it, and story {@code s} has its floor at {@code y = 4s}
 * and three blocks of headroom above. Widths and depths are odd so walls are symmetric.
 */
public final class Houses {
    private static final int STORY = 4;

    private Houses() {
    }

    /** A one-story cottage, 5 to 9 wide. */
    public static Blueprint cottage(RandomSource random) {
        int w = odd(random, 5, 9), d = w == 5 ? 7 : odd(random, 5, 7);
        Plan plan = new Plan(w, d, 1, Style.random(random), random.nextInt(4) == 0, random.nextInt(3) > 0);
        plan.rooms.add(new Furnish.Item[]{Furnish.Item.BED, Furnish.Item.CHEST, Furnish.Item.CRAFTING_TABLE,
                Furnish.Item.BARREL, Furnish.Item.FURNACE, Furnish.Item.BOOKSHELF});
        return build(plan, random);
    }

    /** A two-story town house: often a stone ground floor under a timber upper floor. */
    public static Blueprint house(RandomSource random) {
        int w = odd(random, 7, 9), d = odd(random, 7, 9);
        Plan plan = new Plan(w, d, 2, Style.random(random), random.nextBoolean(), random.nextBoolean());
        plan.rooms.add(new Furnish.Item[]{Furnish.Item.CRAFTING_TABLE, Furnish.Item.FURNACE, Furnish.Item.BARREL,
                Furnish.Item.CHEST, Furnish.Item.BOOKSHELF, Furnish.Item.BARREL});
        plan.rooms.add(new Furnish.Item[]{Furnish.Item.BED, Furnish.Item.BED, Furnish.Item.CHEST, Furnish.Item.BOOKSHELF});
        return build(plan, random);
    }

    /** A long hall, 11 to 15 wide, sometimes with a loft floor. */
    public static Blueprint longhouse(RandomSource random) {
        int w = odd(random, 11, 15), d = odd(random, 7, 9);
        int stories = random.nextInt(3) == 0 ? 2 : 1;
        Plan plan = new Plan(w, d, stories, Style.random(random), false, random.nextBoolean());
        plan.rooms.add(new Furnish.Item[]{Furnish.Item.BED, Furnish.Item.BED, Furnish.Item.BED, Furnish.Item.CHEST,
                Furnish.Item.CHEST, Furnish.Item.BARREL, Furnish.Item.BARREL, Furnish.Item.CRAFTING_TABLE,
                Furnish.Item.FURNACE});
        if (stories == 2) {
            plan.rooms.add(new Furnish.Item[]{Furnish.Item.BARREL, Furnish.Item.BARREL, Furnish.Item.CHEST, Furnish.Item.BED});
        }
        return build(plan, random);
    }

    /**
     * A smithy: a stone-floored cottage with a forge (a blast furnace at the foot of the chimney),
     * an anvil, a smithing table, a grindstone and a quenching tub, and a bed for the smith.
     */
    public static Blueprint smithy(RandomSource random) {
        int w = odd(random, 7, 9), d = odd(random, 5, 7);
        Plan plan = new Plan(w, d, 1, Style.random(random), true, true);
        plan.hearth = Furnish.Item.BLAST_FURNACE;
        plan.loot = "bobquest:chests/smithy";
        plan.rooms.add(new Furnish.Item[]{Furnish.Item.ANVIL, Furnish.Item.SMITHING_TABLE, Furnish.Item.GRINDSTONE,
                Furnish.Item.CAULDRON, Furnish.Item.CHEST, Furnish.Item.BED, Furnish.Item.BARREL});
        return build(plan, random);
    }

    /**
     * A tavern: a long hall with tables and chairs down the middle, a kitchen corner (cooking pot,
     * a smoker at the chimney, barrels) and beds to rent, upstairs when there is a loft.
     */
    public static Blueprint tavern(RandomSource random) {
        int w = odd(random, 11, 15), d = odd(random, 7, 9);
        int stories = random.nextBoolean() ? 2 : 1;
        Plan plan = new Plan(w, d, stories, Style.random(random), false, true);
        plan.hearth = Furnish.Item.SMOKER;
        plan.loot = "bobquest:chests/tavern";
        plan.tables = 2 + random.nextInt(2);
        if (stories == 2) {
            plan.rooms.add(new Furnish.Item[]{Furnish.Item.BOUNTY_BOARD, Furnish.Item.COOKING_POT, Furnish.Item.BARREL, Furnish.Item.BARREL,
                    Furnish.Item.BARREL, Furnish.Item.CHEST, Furnish.Item.CRAFTING_TABLE});
            plan.rooms.add(new Furnish.Item[]{Furnish.Item.BED, Furnish.Item.BED, Furnish.Item.BED, Furnish.Item.CHEST,
                    Furnish.Item.BED});
        } else {
            plan.rooms.add(new Furnish.Item[]{Furnish.Item.BOUNTY_BOARD, Furnish.Item.COOKING_POT, Furnish.Item.BARREL, Furnish.Item.BARREL,
                    Furnish.Item.BARREL, Furnish.Item.BED, Furnish.Item.BED, Furnish.Item.CHEST});
        }
        return build(plan, random);
    }

    /**
     * An alchemist's house: a brewing stand, a cauldron and shelves of books downstairs, stores
     * of ingredients, and the alchemist's bed, upstairs in a two-story house.
     */
    public static Blueprint alchemist(RandomSource random) {
        boolean twoStory = random.nextBoolean();
        int w = odd(random, 7, 9), d = twoStory ? odd(random, 7, 9) : 7;
        Plan plan = new Plan(w, d, twoStory ? 2 : 1, Style.random(random), twoStory && random.nextBoolean(), random.nextBoolean());
        plan.loot = "bobquest:chests/alchemist";
        plan.rooms.add(new Furnish.Item[]{Furnish.Item.BREWING_STAND, Furnish.Item.CAULDRON, Furnish.Item.BOOKSHELF,
                Furnish.Item.BOOKSHELF, Furnish.Item.BARREL, Furnish.Item.CHEST, Furnish.Item.BREWING_STAND,
                twoStory ? Furnish.Item.BOOKSHELF : Furnish.Item.BED});
        if (twoStory) {
            plan.rooms.add(new Furnish.Item[]{Furnish.Item.BED, Furnish.Item.CHEST, Furnish.Item.BOOKSHELF, Furnish.Item.BARREL});
        }
        return build(plan, random);
    }

    /** An odd number from {@code lo} to {@code hi} (both odd). */
    static int odd(RandomSource random, int lo, int hi) {
        return lo + 2 * random.nextInt((hi - lo) / 2 + 1);
    }

    /** What to build: size, stories, materials, a stone ground floor, a chimney, and each story's furniture. */
    static final class Plan {
        final int w, d, stories;
        final Style style;
        final boolean stoneGround, chimney;
        final java.util.List<Furnish.Item[]> rooms = new java.util.ArrayList<>();
        /** What stands at the foot of the chimney. */
        Furnish.Item hearth = Furnish.Item.FURNACE;
        /** The loot table for this building's own chests and barrels, or null for the structure's. */
        String loot;
        /** Tables with chairs on the ground floor. */
        int tables;

        Plan(int w, int d, int stories, Style style, boolean stoneGround, boolean chimney) {
            this.w = w;
            this.d = d;
            this.stories = stories;
            this.style = style;
            this.stoneGround = stoneGround;
            this.chimney = chimney;
        }

        BlockState wallFor(int story) {
            return story == 0 && stoneGround ? style.base() : style.wall();
        }
    }

    static Blueprint build(Plan p, RandomSource random) {
        Blueprint b = new Blueprint();
        Style s = p.style;
        int w = p.w, d = p.d, top = STORY * p.stories;
        int doorX = w >= 9 && random.nextBoolean() ? w / 2 + (random.nextBoolean() ? 2 : -2) : w / 2;

        // Footing and floors.
        b.fill(0, 0, 0, w - 1, 0, d - 1, s.base());
        b.fill(1, 0, 1, w - 2, 0, d - 2, s.floor());
        for (int story = 0; story < p.stories; story++) {
            int yf = STORY * story;
            BlockState wall = p.wallFor(story);
            perimeter(b, w, d, yf + 1, yf + 3, wall);
            b.fill(1, yf + 1, 1, w - 2, yf + 3, d - 2, Blocks.AIR.defaultBlockState());
            if (story > 0) {
                b.fill(1, yf, 1, w - 2, yf, d - 2, s.floor());
                beams(b, s, w, d, yf);
            }
            if (wall != s.base()) {
                posts(b, s, w, d, yf + 1, yf + 3);
            }
        }
        // Ceiling under the roof, and the top beams.
        b.fill(1, top, 1, w - 2, top, d - 2, s.floor());
        beams(b, s, w, d, top);
        // Corner posts on timber stories, from the floor below to the beam above.
        for (int x : new int[]{0, w - 1}) {
            for (int z : new int[]{0, d - 1}) {
                for (int story = 0; story < p.stories; story++) {
                    if (p.wallFor(story) != s.base()) {
                        b.fill(x, STORY * story + 1, z, x, STORY * story + STORY, z, s.frame(Direction.Axis.Y));
                    }
                }
            }
        }

        // Front door, doorstep and the spot in front of it.
        b.set(doorX, 1, 0, s.door().defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        b.set(doorX, 2, 0, s.door().defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        b.set(doorX, 0, -1, s.base());
        b.fill(doorX, 1, -1, doorX, 2, -1, Blocks.AIR.defaultBlockState());
        b.mark(Blueprint.DOOR, new BlockPos(doorX, 1, -1));

        // Windows: every other block along each wall at eye height, skipping posts and the door.
        for (int story = 0; story < p.stories; story++) {
            int y = STORY * story + 2;
            for (int x = 2; x <= w - 3; x += 2) {
                if (x % 4 != 0 || p.wallFor(story) == s.base()) {
                    if (!(story == 0 && Math.abs(x - doorX) <= 1)) {
                        b.set(x, y, 0, Blocks.GLASS_PANE.defaultBlockState());
                    }
                    b.set(x, y, d - 1, Blocks.GLASS_PANE.defaultBlockState());
                }
            }
            for (int z = 2; z <= d - 3; z += 2) {
                if (z % 4 != 0 || p.wallFor(story) == s.base()) {
                    b.set(0, y, z, Blocks.GLASS_PANE.defaultBlockState());
                    b.set(w - 1, y, z, Blocks.GLASS_PANE.defaultBlockState());
                }
            }
        }

        gableRoof(b, s, w, d, top, p.wallFor(p.stories - 1));

        // Ladder up through the floors, in the back-left corner.
        java.util.Set<Long> ladder = new java.util.HashSet<>();
        if (p.stories > 1) {
            BlockState rung = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
            b.fill(1, 1, d - 2, 1, STORY * (p.stories - 1), d - 2, rung);
            ladder.add(Furnish.key(1, d - 2));
            ladder.add(Furnish.key(2, d - 2));
        }

        // Chimney up the back wall, with a furnace at its foot and smoke at the top.
        java.util.Set<Long> chimneyCells = new java.util.HashSet<>();
        if (p.chimney) {
            int cx = w - 2;
            int ridge = b.max().getY();
            b.fill(cx, 1, d - 1, cx, ridge + 1, d - 1, s.base());
            b.set(cx, ridge + 2, d - 1, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
            chimneyCells.add(Furnish.key(cx, d - 2));
        }

        // Furniture, a lantern and a reachable spot on each story.
        for (int story = 0; story < p.stories; story++) {
            int yf = STORY * story;
            java.util.Set<Long> reserved = new java.util.HashSet<>(ladder);
            Furnish room = new Furnish(b, random, yf + 1, 1, 1, w - 2, d - 2);
            if (story == 0) {
                room.entrance(doorX, 1);
                reserved.add(Furnish.key(doorX, 2));
            } else {
                room.entrance(1, d - 2);
            }
            room.reserve(reserved);
            room.loot(p.loot);
            if (story == 0 && p.chimney) {
                room.placeAt(w - 2, d - 2, p.hearth, Direction.NORTH);
            }
            if (story == 0 && p.tables > 0) {
                room.tables(p.tables);
            }
            java.util.List<Furnish.Item> items = new java.util.ArrayList<>(java.util.List.of(
                    p.rooms.get(Math.min(story, p.rooms.size() - 1))));
            if (story == 0 && p.chimney) {
                items.remove(p.hearth);
            }
            room.place(items);
            room.rug(Furnish.RUGS[random.nextInt(Furnish.RUGS.length)]);
            room.lantern(Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            room.markReach();
        }
        return b;
    }

    /** The four walls between two heights. */
    static void perimeter(Blueprint b, int w, int d, int y0, int y1, BlockState state) {
        b.fill(0, y0, 0, w - 1, y1, 0, state);
        b.fill(0, y0, d - 1, w - 1, y1, d - 1, state);
        b.fill(0, y0, 0, 0, y1, d - 1, state);
        b.fill(w - 1, y0, 0, w - 1, y1, d - 1, state);
    }

    /** Horizontal frame logs around the walls at one height. */
    static void beams(Blueprint b, Style s, int w, int d, int y) {
        b.fill(0, y, 0, w - 1, y, 0, s.frame(Direction.Axis.X));
        b.fill(0, y, d - 1, w - 1, y, d - 1, s.frame(Direction.Axis.X));
        b.fill(0, y, 1, 0, y, d - 2, s.frame(Direction.Axis.Z));
        b.fill(w - 1, y, 1, w - 1, y, d - 2, s.frame(Direction.Axis.Z));
    }

    /** Upright frame logs every four blocks along long walls. */
    static void posts(Blueprint b, Style s, int w, int d, int y0, int y1) {
        for (int x = 4; x <= w - 5; x += 4) {
            b.fill(x, y0, 0, x, y1, 0, s.frame(Direction.Axis.Y));
            b.fill(x, y0, d - 1, x, y1, d - 1, s.frame(Direction.Axis.Y));
        }
        for (int z = 4; z <= d - 5; z += 4) {
            b.fill(0, y0, z, 0, y1, z, s.frame(Direction.Axis.Y));
            b.fill(w - 1, y0, z, w - 1, y1, z, s.frame(Direction.Axis.Y));
        }
    }

    /**
     * A gabled roof with its ridge along the longer side and a one-block overhang all round. Rows
     * of stairs climb one block per row from the eaves; where they meet there is a slab or the
     * stairs touch. The triangular gable ends are filled with {@code gable}, with a small window
     * when there is room, and the attic under the roof is cleared.
     */
    static void gableRoof(Blueprint b, Style s, int w, int d, int top, BlockState gable) {
        boolean ridgeAlongX = w >= d;
        int across = ridgeAlongX ? d : w;
        int along = ridgeAlongX ? w : d;
        Direction up = ridgeAlongX ? Direction.SOUTH : Direction.EAST;
        for (int k = 0; ; k++) {
            int a = -1 + k, c = across - k;
            if (a > c) {
                break;
            }
            int y = top + k;
            for (int t = -1; t <= along; t++) {
                if (a == c) {
                    put(b, ridgeAlongX, a, y, t, s.slab(false));
                } else {
                    put(b, ridgeAlongX, a, y, t, s.stairs(up, false));
                    put(b, ridgeAlongX, c, y, t, s.stairs(up.getOpposite(), false));
                }
            }
            if (k >= 1) {
                for (int u = a + 1; u <= c - 1; u++) {
                    for (int t = 0; t < along; t++) {
                        boolean end = t == 0 || t == along - 1;
                        boolean window = end && k == 2 && c - a - 1 >= 3 && u == (a + c) / 2;
                        put(b, ridgeAlongX, u, y, t, window ? Blocks.GLASS_PANE.defaultBlockState()
                                : end ? gable : Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
    }

    private static void put(Blueprint b, boolean ridgeAlongX, int across, int y, int along, BlockState state) {
        if (ridgeAlongX) {
            b.set(along, y, across, state);
        } else {
            b.set(across, y, along, state);
        }
    }
}
