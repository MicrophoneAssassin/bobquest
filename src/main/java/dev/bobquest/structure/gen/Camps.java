package dev.bobquest.structure.gen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;

/**
 * Bandit camps: a log palisade with a gate at the front (and sometimes a gap in one side), a campfire
 * in the middle, the leader's big tent at the back, two to five smaller tents, and a low lookout in a
 * front corner. {@link Blueprint#STASH} marks the leader's tent as the place for the encounter's stash.
 *
 * <p>The ground has no real dirt in it, so no trees grow inside when the area is decorated later.
 * Nothing next to a tent or the palisade can be climbed to get on top of them.
 */
public final class Camps {
    /** Height of the lookout's floor. */
    public static final int LOOKOUT_FLOOR = 4;

    private static final BlockState[][] WOOL = {
            {Blocks.WHITE_WOOL.defaultBlockState(), Blocks.LIGHT_GRAY_WOOL.defaultBlockState()},
            {Blocks.BROWN_WOOL.defaultBlockState(), Blocks.WHITE_WOOL.defaultBlockState()},
            {Blocks.GRAY_WOOL.defaultBlockState(), Blocks.LIGHT_GRAY_WOOL.defaultBlockState()},
            {Blocks.GREEN_WOOL.defaultBlockState(), Blocks.BROWN_WOOL.defaultBlockState()},
    };
    /** The leader's tent and the gate's banners: two wools and the banner. */
    private static final BlockState[][] COLORS = {
            {Blocks.RED_WOOL.defaultBlockState(), Blocks.WHITE_WOOL.defaultBlockState(), Blocks.RED_WALL_BANNER.defaultBlockState()},
            {Blocks.BLACK_WOOL.defaultBlockState(), Blocks.RED_WOOL.defaultBlockState(), Blocks.BLACK_WALL_BANNER.defaultBlockState()},
            {Blocks.BLUE_WOOL.defaultBlockState(), Blocks.LIGHT_GRAY_WOOL.defaultBlockState(), Blocks.BLUE_WALL_BANNER.defaultBlockState()},
            {Blocks.PURPLE_WOOL.defaultBlockState(), Blocks.GRAY_WOOL.defaultBlockState(), Blocks.PURPLE_WALL_BANNER.defaultBlockState()},
    };
    private static final Block[] BEDROLLS = {Blocks.BROWN_CARPET, Blocks.GREEN_CARPET, Blocks.GRAY_CARPET, Blocks.RED_CARPET};
    private static final BlockState LOG = Blocks.OAK_LOG.defaultBlockState(), FENCE = Blocks.OAK_FENCE.defaultBlockState();

    private final Blueprint b = new Blueprint();
    private final RandomSource random;
    private final int width, depth;
    /** How much each corner is cut off: front left, front right, back left, back right. */
    private final int[] cut = new int[4];
    /** Ground cells with something on them, or kept free for walking. */
    private final Set<BlockPos> taken = new HashSet<>();
    private final List<Tent> tents = new ArrayList<>();
    private final BlockState[] wool, colors;
    private BlockPos fire;
    private int gate;
    private boolean hasLookout;

    private Camps(RandomSource random) {
        this.random = random;
        width = 19 + random.nextInt(7);
        depth = 20 + random.nextInt(6);
        for (int i = 0; i < 4; i++) {
            cut[i] = 1 + random.nextInt(i < 2 ? 5 : 4);
        }
        wool = WOOL[random.nextInt(WOOL.length)];
        colors = COLORS[random.nextInt(COLORS.length)];
    }

    public static Blueprint bandit(RandomSource random) {
        // An unlucky shape can leave too little room; then another is drawn.
        Camps camp = new Camps(random);
        Blueprint b = camp.build();
        for (int i = 0; i < 20 && (camp.tents.size() < 4 || !camp.hasLookout); i++) {
            camp = new Camps(random);
            b = camp.build();
        }
        // The leader's tent, the lookout and two more.
        return b;
    }

    private Blueprint build() {
        gate = width / 2 - 2 + random.nextInt(5);
        ground();
        palisade();
        gate();
        campfire();
        leaderTent();
        lookout();
        smallTents();
        clutter();
        b.mark(Blueprint.REACH, fire.offset(1, 0, 1));
        return b;
    }

    // ---- The ground and the fence round it ----

    private boolean inside(int x, int z) {
        int rx = width - 1 - x, rz = depth - 1 - z;
        return x >= 0 && z >= 0 && rx >= 0 && rz >= 0
                && x + z >= cut[0] && rx + z >= cut[1] && x + rz >= cut[2] && rx + rz >= cut[3];
    }

    private boolean onPalisade(int x, int z) {
        return inside(x, z) && !(inside(x - 1, z) && inside(x + 1, z) && inside(x, z - 1) && inside(x, z + 1));
    }

    /** A cell within the palisade. */
    private boolean within(int x, int z) {
        return inside(x, z) && !onPalisade(x, z);
    }

    private void ground() {
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < depth; z++) {
                if (inside(x, z)) {
                    b.set(x, 0, z, trodden());
                }
            }
        }
    }

    private BlockState trodden() {
        int roll = random.nextInt(10);
        return (roll < 5 ? Blocks.PACKED_MUD : roll < 8 ? Blocks.DIRT_PATH : Blocks.GRAVEL).defaultBlockState();
    }

    private void palisade() {
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < depth; z++) {
                if (onPalisade(x, z)) {
                    b.fill(x, 0, z, x, random.nextInt(3) == 0 ? 4 : 3, z, LOG);
                }
            }
        }
        // Some camps have let a piece of one side fall: a second way in, two wide, nearer the gate than the leader.
        if (random.nextInt(3) == 0) {
            int x = random.nextBoolean() ? 0 : width - 1;
            int z = 7 + random.nextInt(3);
            for (int i = 0; i < 2; i++) {
                for (int y = 1; y <= 4; y++) {
                    b.remove(new BlockPos(x, y, z + i));
                }
                b.set(x, 0, z + i, trodden());
                keepFree(x, z + i, 2);
            }
        }
    }

    private void gate() {
        for (int x = gate - 1; x <= gate + 1; x++) {
            for (int y = 1; y <= 4; y++) {
                b.remove(new BlockPos(x, y, 0));
            }
            b.set(x, 0, 0, Blocks.DIRT_PATH.defaultBlockState());
            b.set(x, 0, -1, Blocks.DIRT_PATH.defaultBlockState());
            for (int z = 0; z <= 3; z++) {
                taken.add(new BlockPos(x, 0, z));
            }
        }
        boolean beam = random.nextInt(3) > 0;
        if (beam) {
            b.fill(gate - 2, 4, 0, gate + 2, 4, 0, LOG.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        }
        for (int x : new int[] {gate - 2, gate + 2}) {
            b.fill(x, 1, 0, x, beam ? 3 : 4, 0, LOG);
            b.set(x, 5, 0, Blocks.TORCH.defaultBlockState());
            b.set(x, 3, -1, colors[2].setValue(WallBannerBlock.FACING, Direction.NORTH));
        }
        b.mark(Blueprint.DOOR, new BlockPos(gate, 1, -1));
    }

    /** A smoky fire (a hay bale under it sends the smoke high, to be seen from afar) with logs to sit on. */
    private void campfire() {
        fire = new BlockPos(width / 2 - 1 + random.nextInt(3), 1, depth / 2 - 3 + random.nextInt(2));
        b.set(fire.below(), Blocks.HAY_BLOCK.defaultBlockState());
        b.set(fire, Blocks.CAMPFIRE.defaultBlockState());
        for (Direction side : Direction.Plane.HORIZONTAL) {
            b.set(fire.below().relative(side), Blocks.COBBLESTONE.defaultBlockState());
        }
        int bare = random.nextInt(6);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (side.get2DDataValue() == bare) {
                continue;
            }
            Direction along = side.getClockWise();
            BlockState seat = Blocks.STRIPPED_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, along.getAxis());
            int from = random.nextInt(2) - 1, to = from == 0 ? 1 : random.nextInt(2);
            for (int i = from; i <= to; i++) {
                b.set(fire.relative(side, 2).relative(along, i), seat);
            }
        }
        keepFree(fire.getX(), fire.getZ(), 3);
    }

    private void keepFree(int x, int z, int around) {
        for (int dx = -around; dx <= around; dx++) {
            for (int dz = -around; dz <= around; dz++) {
                taken.add(new BlockPos(x + dx, 0, z + dz));
            }
        }
    }

    // ---- Tents ----

    /**
     * A rectangle on the ground with its front towards {@code front}. Its own coordinates are i across
     * the front, y up and k back from the front.
     */
    private record Tent(int x, int z, int w, int d, Direction front) {
        BlockPos at(int i, int y, int k) {
            return switch (front) {
                case SOUTH -> new BlockPos(x + w - 1 - i, y, z + d - 1 - k);
                case WEST -> new BlockPos(x + k, y, z + w - 1 - i);
                case EAST -> new BlockPos(x + d - 1 - k, y, z + i);
                default -> new BlockPos(x + i, y, z + k);
            };
        }

        /** The direction i grows in. */
        Direction across() {
            return front.getClockWise();
        }
    }

    /** Whether a tent fits: within the palisade, off everything taken, and open ground for two cells in front. */
    private boolean fits(Tent t) {
        for (int i = 0; i < t.w; i++) {
            for (int k = -2; k < t.d; k++) {
                BlockPos p = t.at(i, 0, k);
                if (!within(p.getX(), p.getZ()) || k >= 0 && taken.contains(p)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Takes the tent's ground, a cell round it and two in front. */
    private void take(Tent t) {
        tents.add(t);
        for (int i = -1; i <= t.w; i++) {
            for (int k = -2; k <= t.d; k++) {
                taken.add(t.at(i, 0, k));
            }
        }
    }

    private void set(Tent t, int i, int y, int k, BlockState state) {
        b.set(t.at(i, y, k), state);
    }

    /** Walls two high, then a roof stepping in to a ridge, in two wools striped front to back. The back is closed. */
    private void canvas(Tent t, BlockState main, BlockState stripe, int stripes) {
        for (int k = 0; k < t.d; k++) {
            BlockState cloth = k % stripes == stripes - 1 ? stripe : main;
            for (int i = 0; i < t.w; i++) {
                int in = Math.min(i, t.w - 1 - i);
                if (in == 0) {
                    set(t, i, 1, k, cloth);
                    set(t, i, 2, k, cloth);
                } else {
                    set(t, i, 2 + in, k, cloth);
                    if (k == t.d - 1) {
                        for (int y = 1; y < 2 + in; y++) {
                            set(t, i, y, k, cloth);
                        }
                    }
                }
            }
        }
    }

    private void bedroll(Tent t, int i, int k) {
        set(t, i, 1, k, Blocks.WHITE_CARPET.defaultBlockState());
        set(t, i, 1, k - 1, BEDROLLS[random.nextInt(BEDROLLS.length)].defaultBlockState());
    }

    /** The leader's tent, 7 wide, at the back facing the gate: a bed, a chest, a lantern, and room for the stash. */
    private void leaderTent() {
        int d = depth < 22 ? 6 : 6 + random.nextInt(2);
        int x = Math.clamp(width / 2 - 3 + random.nextInt(5) - 2, Math.max(2, cut[2] - 1), width - 9 - Math.max(0, cut[3] - 3));
        Tent t = new Tent(x, depth - 2 - d, 7, d, Direction.NORTH);
        take(t);
        canvas(t, colors[0], colors[1], 2 + random.nextInt(2));
        for (int i = 1; i <= 5; i++) {
            for (int k = 0; k < d - 1; k++) {
                set(t, i, 0, k, Blocks.SPRUCE_PLANKS.defaultBlockState());
            }
        }
        // Flaps half across the front, with the way in between them.
        if (random.nextBoolean()) {
            for (int i : new int[] {1, 5}) {
                set(t, i, 1, 0, colors[0]);
                set(t, i, 2, 0, colors[0]);
            }
        }
        boolean left = random.nextBoolean();
        int bedSide = left ? 1 : 5, other = 6 - bedSide;
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
        set(t, bedSide, 1, d - 3, bed.setValue(BedBlock.PART, BedPart.FOOT));
        set(t, bedSide, 1, d - 2, bed.setValue(BedBlock.PART, BedPart.HEAD));
        set(t, other, 1, 2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, left ? Direction.WEST : Direction.EAST));
        set(t, 3, 4, 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        b.mark(Blueprint.STASH, t.at(3, 1, d - 2));
        b.mark(Blueprint.REACH, t.at(3, 1, d - 2));
        b.mark(Blueprint.REACH, t.at(3, 1, 1));
    }

    private void smallTents() {
        int area = width * depth;
        int wanted = 2 + random.nextInt(2) + (area > 460 ? 1 : 0) + (area > 560 ? 1 : 0);
        for (int n = 0; n < wanted; n++) {
            boolean open = n > 0 && random.nextInt(3) == 0;
            Tent best = null;
            int bestScore = Integer.MIN_VALUE;
            // The spot furthest from the fire of the first few that fit, so tents end up along the palisade.
            for (int attempt = 0, found = 0; attempt < 600 && found < 8; attempt++) {
                Direction front = Direction.Plane.HORIZONTAL.getRandomDirection(random);
                int w = 5, d = open ? 3 : 4 + random.nextInt(2);
                boolean turned = front.getAxis() == Direction.Axis.X;
                Tent t = new Tent(1 + random.nextInt(width - 2), 1 + random.nextInt(depth - 2), w, d, front);
                int cx = t.x + (turned ? d : w) / 2, cz = t.z + (turned ? w : d) / 2;
                // Its front looks towards the fire.
                int toFire = (fire.getX() - cx) * front.getStepX() + (fire.getZ() - cz) * front.getStepZ();
                if (toFire < 3 || !fits(t)) {
                    continue;
                }
                found++;
                int score = Math.abs(fire.getX() - cx) + Math.abs(fire.getZ() - cz);
                if (score > bestScore) {
                    bestScore = score;
                    best = t;
                }
            }
            if (best == null) {
                continue;
            }
            take(best);
            if (open) {
                awning(best);
            } else {
                sleepingTent(best);
            }
        }
    }

    private void sleepingTent(Tent t) {
        BlockState main = wool[random.nextInt(2)];
        canvas(t, main, random.nextBoolean() ? main : wool[0] == main ? wool[1] : wool[0], 2);
        int back = t.d - 2;
        bedroll(t, 1, back);
        if (random.nextInt(3) > 0) {
            bedroll(t, 3, back);
        } else {
            set(t, 3, 1, back, barrel());
        }
        b.mark(Blueprint.REACH, t.at(2, 1, back));
    }

    /** A cloth roof on two posts with a closed back: a bedroll or two, or stores. */
    private void awning(Tent t) {
        BlockState cloth = wool[random.nextInt(2)];
        for (int i = 0; i < t.w; i++) {
            for (int k = 0; k < t.d; k++) {
                set(t, i, 3, k, cloth);
            }
            set(t, i, 1, t.d - 1, cloth);
            set(t, i, 2, t.d - 1, cloth);
        }
        for (int i : new int[] {0, t.w - 1}) {
            set(t, i, 1, 0, FENCE);
            set(t, i, 2, 0, FENCE);
        }
        if (random.nextBoolean()) {
            bedroll(t, 1, 1);
            bedroll(t, 3, 1);
        } else {
            set(t, 1, 1, 1, barrel());
            set(t, 3, 1, 1, random.nextBoolean() ? Blocks.HAY_BLOCK.defaultBlockState() : Blocks.CRAFTING_TABLE.defaultBlockState());
        }
        b.mark(Blueprint.REACH, t.at(2, 1, 1));
    }

    private BlockState barrel() {
        return Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING,
                random.nextInt(3) > 0 ? Direction.UP : Direction.Plane.HORIZONTAL.getRandomDirection(random));
    }

    // ---- The lookout ----

    /** A 4 by 4 platform on posts, one block above the palisade, in a front corner with its ladder on the camp's side. */
    private void lookout() {
        boolean left = gate == width / 2 ? random.nextBoolean() : gate > width / 2;
        Tent best = null;
        for (int z = 1; z <= 7 && best == null; z++) {
            for (int step = 1; step <= 6 && best == null; step++) {
                Tent t = new Tent(left ? step : width - 4 - step, z, 4, 4, random.nextBoolean() ? Direction.SOUTH : left ? Direction.EAST : Direction.WEST);
                boolean clear = true;
                for (int i = 0; i < 4; i++) {
                    for (int k = -1; k < 4; k++) {
                        BlockPos p = t.at(i, 0, k);
                        clear &= within(p.getX(), p.getZ()) && !taken.contains(p);
                    }
                }
                if (clear) {
                    best = t;
                }
            }
        }
        if (best == null) {
            return;
        }
        take(best);
        hasLookout = true;
        Tent t = best;
        for (int i : new int[] {0, 3}) {
            for (int k : new int[] {0, 3}) {
                for (int y = 0; y < LOOKOUT_FLOOR; y++) {
                    set(t, i, y, k, LOG);
                }
            }
        }
        for (int i = 0; i < 4; i++) {
            for (int k = 0; k < 4; k++) {
                set(t, i, LOOKOUT_FLOOR, k, Blocks.OAK_PLANKS.defaultBlockState());
                if ((i == 0 || i == 3 || k == 0 || k == 3) && !(i == 1 && k == 0)) {
                    set(t, i, LOOKOUT_FLOOR + 1, k, FENCE);
                }
            }
        }
        for (int y = 1; y <= LOOKOUT_FLOOR; y++) {
            set(t, 1, y, 0, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, t.across()));
        }
        set(t, random.nextBoolean() ? 0 : 3, LOOKOUT_FLOOR + 2, 3, Blocks.LANTERN.defaultBlockState());
        set(t, 2, 1, 2, random.nextBoolean() ? barrel() : Blocks.HAY_BLOCK.defaultBlockState());
        b.mark(Blueprint.REACH, t.at(1, LOOKOUT_FLOOR + 1, 1));
    }

    // ---- Clutter ----

    /** Small groups of things along the palisade. Each is kept only if nobody's way is cut off by it. */
    private void clutter() {
        List<BlockPos> spots = new ArrayList<>();
        for (int x = 1; x < width - 1; x++) {
            for (int z = 1; z < depth - 1; z++) {
                if (within(x, z) && (onPalisade(x - 1, z) || onPalisade(x + 1, z) || onPalisade(x, z - 1) || onPalisade(x, z + 1))) {
                    spots.add(new BlockPos(x, 1, z));
                }
            }
        }
        // A tent set into a cut corner can leave a pocket of ground behind it; that is fine.
        int cutOff = unreachable();
        int groups = 4 + random.nextInt(4);
        int kind = random.nextInt(6);
        for (int attempt = 0; attempt < 60 && groups > 0; attempt++) {
            BlockPos p = spots.get(random.nextInt(spots.size()));
            Direction along = random.nextBoolean() ? Direction.EAST : Direction.SOUTH;
            List<BlockPos> cells = new ArrayList<>(List.of(p, p.relative(along)));
            List<BlockState> things = new ArrayList<>();
            switch (kind % 6) {
                case 0 -> things.addAll(List.of(barrel(), barrel()));
                case 1 -> {
                    cells.add(p.relative(along, 2));
                    BlockState log = LOG.setValue(RotatedPillarBlock.AXIS, along.getAxis());
                    things.addAll(List.of(log, log, log));
                }
                case 2 -> things.addAll(List.of(Blocks.HAY_BLOCK.defaultBlockState(),
                        Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, along.getAxis())));
                case 3 -> things.addAll(List.of(Blocks.CRAFTING_TABLE.defaultBlockState(),
                        Blocks.GRINDSTONE.defaultBlockState().setValue(GrindstoneBlock.FACE, AttachFace.FLOOR).setValue(GrindstoneBlock.FACING, along)));
                case 4 -> things.addAll(List.of(Blocks.HAY_BLOCK.defaultBlockState(), Blocks.CAULDRON.defaultBlockState()));
                default -> {
                    // A hay bale with a target on it, for practice; too tall to step onto.
                    cells.remove(1);
                    things.add(Blocks.HAY_BLOCK.defaultBlockState());
                }
            }
            if (!cells.stream().allMatch(c -> within(c.getX(), c.getZ()) && !taken.contains(c.below()))) {
                continue;
            }
            for (int i = 0; i < cells.size(); i++) {
                b.set(cells.get(i), things.get(i));
            }
            if (unreachable() > cutOff) {
                cells.forEach(b::remove);
                continue;
            }
            if (kind % 6 == 5) {
                b.set(p.above(), Blocks.TARGET.defaultBlockState());
            }
            cells.forEach(c -> keepFree(c.getX(), c.getZ(), 1));
            groups--;
            kind++;
        }
        // Lanterns on posts, one each side of the way from the gate to the fire if there is room.
        for (int x : new int[] {gate - 2, gate + 2}) {
            BlockPos p = new BlockPos(x, 1, 3);
            if (within(x, 3) && !taken.contains(p.below())) {
                b.set(p, FENCE);
                b.set(p.above(), FENCE);
                b.set(p.above(2), Blocks.LANTERN.defaultBlockState());
            }
        }
    }

    /** How many open cells of ground can't be walked to from the gate. */
    private int unreachable() {
        Set<BlockPos> seen = new HashSet<>(Set.of(b.door()));
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(seen);
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos n = p.relative(side);
                if (openGround(n) && seen.add(n)) {
                    queue.add(n);
                }
            }
        }
        int count = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < depth; z++) {
                BlockPos p = new BlockPos(x, 1, z);
                if (within(x, z) && openGround(p) && !seen.contains(p)) {
                    count++;
                }
            }
        }
        return count;
    }

    private boolean openGround(BlockPos p) {
        BlockState state = b.get(p);
        return b.isSet(p.getX(), 0, p.getZ()) && (state == null || !state.isSolid() && !state.is(Blocks.CAMPFIRE) && !state.is(Blocks.OAK_FENCE)
                && !state.is(Blocks.CAULDRON) && !state.is(Blocks.GRINDSTONE));
    }
}
