package dev.bobquest.structure.gen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Rotation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Lays out a town from a seed and the shape of the ground, without touching the world.
 *
 * <p>A town grows from a square with a well in the middle. Two to four roads, three blocks wide,
 * run out from the square's sides, and long ones may grow a side road. A road follows the
 * ground and stops where it would climb more than a block at a step, reach water, wander too far
 * up or down from the square, or run into something already planned.
 *
 * <p>Then the lots: every spot beside a road or the square is a slot, nearest the square first.
 * Each building has a role. The first slots go to the roles a town needs (a tavern, a smithy,
 * often an alchemist, half the time a shrine),
 * the rest to homes, with fields further out and sometimes a lookout tower at the end of a road.
 * A building takes a slot only if its whole footprint misses the roads and the square, keeps a
 * block clear of other buildings, stands on dry ground no steeper than {@code maxSlope}, and its
 * door is within a block of the road's height, so every door can be walked to from the road.
 */
public final class TownPlanner {
    /** The ground as the planner sees it. */
    public interface Ground {
        /** The first open block above the ground; trees and plants don't count. */
        int height(int x, int z);

        /** Whether the ground here is water. */
        boolean wet(int x, int z);

        /** The same ground, remembering each column it has looked at. */
        default Ground cached() {
            Ground inner = this;
            Map<Long, Integer> heights = new HashMap<>();
            Map<Long, Boolean> wets = new HashMap<>();
            return new Ground() {
                public int height(int x, int z) {
                    return heights.computeIfAbsent(key(x, z), k -> inner.height(x, z));
                }

                public boolean wet(int x, int z) {
                    return wets.computeIfAbsent(key(x, z), k -> inner.wet(x, z));
                }
            };
        }
    }

    /** What a building in a town is for; each role has its own kind of building and rooms. */
    public enum Role {
        WELL, TAVERN, SMITHY, ALCHEMIST, SHRINE, HOME, FARM, LOOKOUT;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        BuildingType pick(RandomSource random) {
            return switch (this) {
                case WELL -> BuildingType.WELL;
                case TAVERN -> BuildingType.TAVERN;
                case SMITHY -> BuildingType.SMITHY;
                case ALCHEMIST -> BuildingType.ALCHEMIST;
                case SHRINE -> BuildingType.SHRINE;
                case HOME -> random.nextInt(5) < 3 ? BuildingType.COTTAGE : BuildingType.HOUSE;
                case FARM -> BuildingType.FIELD;
                case LOOKOUT -> BuildingType.WATCHTOWER;
            };
        }
    }

    /** What a paved cell becomes: road, the square's paving, or paving with a lamp post. */
    public enum Surface {
        ROAD, SQUARE, LAMP;

        public static Surface byId(int id) {
            return values()[Mth.clamp(id, 0, values().length - 1)];
        }
    }

    /** One building: the spot outside its door, which way its front faces, and how weathered it is. */
    public record Lot(Role role, BuildingType type, long seed, BlockPos doorAt, Direction front, float weathering) {
    }

    public record Cell(int x, int z, Surface kind) {
    }

    /** The square or one road: its cells and the range of ground heights under it. */
    public record Strip(List<Cell> cells, int minY, int maxY) {
    }

    public record Town(BlockPos center, long seed, float weathering, List<Lot> lots, List<Strip> strips) {
        public long count(Role role) {
            return lots.stream().filter(l -> l.role() == role).count();
        }

        /** Buildings you can walk into (not the well or the fields). */
        public long buildings() {
            return lots.stream().filter(l -> l.type().walkIn()).count();
        }
    }

    /** Half the width of the square. */
    static final int SQUARE = 4;
    /** How far from the centre anything may reach. */
    static final int REACH = 64;
    static final int MIN_ROAD = 8, MAX_LOTS = 24;
    /** How far apart the ground is looked at under a building. */
    static final int SURVEY = 3;

    private record Road(int x0, int z0, Direction dir, int length, int dist) {
        int x(int t) {
            return x0 + dir.getStepX() * t;
        }

        int z(int t) {
            return z0 + dir.getStepZ() * t;
        }
    }

    private record Slot(int x, int z, Direction front, int dist) {
    }

    private record Candidate(BuildingType type, long seed, float weathering, Blueprint blueprint) {
    }

    private final RandomSource random;
    private final Ground ground;
    private final float weathering;
    private final int maxSlope, cx, cz;
    private int squareY;
    private final Set<Long> paved = new HashSet<>(), built = new HashSet<>();
    private final List<Lot> lots = new ArrayList<>();
    private final List<Strip> strips = new ArrayList<>();
    private final List<Road> roads = new ArrayList<>();
    private final Map<Role, Candidate> pending = new EnumMap<>(Role.class);

    private TownPlanner(long seed, int cx, int cz, Ground ground, float weathering, int maxSlope) {
        this.random = RandomSource.create(seed);
        this.ground = ground.cached();
        this.weathering = weathering;
        this.maxSlope = maxSlope;
        this.cx = cx;
        this.cz = cz;
    }

    /**
     * Plans a town round {@code (x, z)}, or returns null when the ground there is no good for one:
     * the square isn't level and dry, no road gets anywhere, or fewer than {@code minBuildings}
     * buildings fit.
     */
    public static Town plan(long seed, int x, int z, Ground ground, float weathering, int maxSlope, int minBuildings) {
        TownPlanner planner = new TownPlanner(seed, x, z, ground, weathering, maxSlope);
        Town town = planner.plan(seed);
        return town == null || town.buildings() < minBuildings ? null : town;
    }

    private Town plan(long seed) {
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int dx = -SQUARE; dx <= SQUARE; dx += SQUARE) {
            for (int dz = -SQUARE; dz <= SQUARE; dz += SQUARE) {
                if (ground.wet(cx + dx, cz + dz)) {
                    return null;
                }
                int h = ground.height(cx + dx, cz + dz);
                lo = Math.min(lo, h);
                hi = Math.max(hi, h);
            }
        }
        if (hi - lo > 2) {
            return null;
        }
        squareY = ground.height(cx, cz);
        square(lo, hi);

        List<Direction> dirs = new ArrayList<>(Direction.Plane.HORIZONTAL.stream().toList());
        Collections.shuffle(dirs, new Random(random.nextLong()));
        int arms = 2 + random.nextInt(3);
        for (int i = 0; i < arms; i++) {
            Direction dir = dirs.get(i);
            road(cx + dir.getStepX() * (SQUARE + 1), cz + dir.getStepZ() * (SQUARE + 1), dir,
                    18 + random.nextInt(19), SQUARE + 1, ground.height(cx + dir.getStepX() * SQUARE, cz + dir.getStepZ() * SQUARE));
        }
        if (roads.isEmpty()) {
            return null;
        }
        for (Road arm : List.copyOf(roads)) {
            if (arm.length() >= 20 && random.nextFloat() < 0.6f) {
                int t = 8 + random.nextInt(arm.length() - 14);
                Direction side = random.nextBoolean() ? arm.dir().getClockWise() : arm.dir().getCounterClockWise();
                road(arm.x(t) + side.getStepX() * 2, arm.z(t) + side.getStepZ() * 2, side, 10 + random.nextInt(11),
                        arm.dist() + t + 2, ground.height(arm.x(t), arm.z(t)));
            }
        }

        if (random.nextBoolean()) {
            Road longest = roads.stream().max(Comparator.comparingInt(Road::length)).orElseThrow();
            tryLot(Role.LOOKOUT, longest.x(longest.length()), longest.z(longest.length()), longest.dir().getOpposite());
        }
        fillLots();
        return new Town(new BlockPos(cx, squareY, cz), seed, weathering, List.copyOf(lots), List.copyOf(strips));
    }

    /** The paved square, with lamp posts at its corners and the well in the middle. */
    private void square(int lo, int hi) {
        List<Cell> cells = new ArrayList<>();
        for (int dx = -SQUARE; dx <= SQUARE; dx++) {
            for (int dz = -SQUARE; dz <= SQUARE; dz++) {
                if (Math.abs(dx) <= 2 && Math.abs(dz) <= 2) {
                    built.add(key(cx + dx, cz + dz));
                    continue;
                }
                boolean corner = Math.abs(dx) == SQUARE && Math.abs(dz) == SQUARE;
                cells.add(new Cell(cx + dx, cz + dz, corner ? Surface.LAMP : Surface.SQUARE));
                paved.add(key(cx + dx, cz + dz));
            }
        }
        strips.add(new Strip(cells, lo, hi));
        Direction front = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        Candidate well = candidate(Role.WELL);
        int x = cx + front.getStepX() * 2, z = cz + front.getStepZ() * 2;
        lots.add(new Lot(Role.WELL, well.type(), well.seed(), new BlockPos(x, ground.height(x, z), z), front, well.weathering()));
    }

    /** A road three blocks wide from {@code (x0, z0)}, as long as the ground allows, up to {@code maxLength}. */
    private void road(int x0, int z0, Direction dir, int maxLength, int dist, int fromY) {
        Direction side = dir.getClockWise();
        int prev = fromY, length = 0, lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int t = 0; t < maxLength; t++) {
            int x = x0 + dir.getStepX() * t, z = z0 + dir.getStepZ() * t;
            if (!free(x, z) || !free(x + side.getStepX(), z + side.getStepZ()) || !free(x - side.getStepX(), z - side.getStepZ())
                    || Math.max(Math.abs(x - cx), Math.abs(z - cz)) > REACH - 16 || ground.wet(x, z)) {
                break;
            }
            int h = ground.height(x, z);
            if (Math.abs(h - prev) > 1 || Math.abs(h - squareY) > 12) {
                break;
            }
            prev = h;
            lo = Math.min(lo, h);
            hi = Math.max(hi, h);
            length++;
        }
        if (length < MIN_ROAD) {
            return;
        }
        List<Cell> cells = new ArrayList<>();
        for (int t = 0; t < length; t++) {
            for (int o = -1; o <= 1; o++) {
                int x = x0 + dir.getStepX() * t + side.getStepX() * o, z = z0 + dir.getStepZ() * t + side.getStepZ() * o;
                cells.add(new Cell(x, z, Surface.ROAD));
                paved.add(key(x, z));
            }
        }
        roads.add(new Road(x0, z0, dir, length, dist));
        strips.add(new Strip(cells, lo, hi));
    }

    /** Gives each slot beside the roads and the square a building, nearest the square first. */
    private void fillLots() {
        List<Slot> slots = new ArrayList<>();
        Set<Direction> armed = new HashSet<>();
        for (Road road : roads) {
            if (road.dist() == SQUARE + 1) {
                armed.add(road.dir());
            }
            for (int t = 1; t < road.length() - 1; t++) {
                for (Direction side : new Direction[]{road.dir().getClockWise(), road.dir().getCounterClockWise()}) {
                    slots.add(new Slot(road.x(t) + side.getStepX() * 2, road.z(t) + side.getStepZ() * 2, side.getOpposite(), road.dist() + t));
                }
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!armed.contains(side)) {
                slots.add(new Slot(cx + side.getStepX() * (SQUARE + 1), cz + side.getStepZ() * (SQUARE + 1), side.getOpposite(), 0));
            }
        }
        Collections.shuffle(slots, new Random(random.nextLong()));
        slots.sort(Comparator.comparingInt(Slot::dist));
        int far = slots.stream().mapToInt(Slot::dist).max().orElse(0) / 2;
        // The roles a town needs take the nearest slots they fit in.
        List<Role> needed = new ArrayList<>(List.of(Role.TAVERN, Role.SMITHY));
        if (random.nextInt(3) < 2) {
            needed.add(Role.ALCHEMIST);
        }
        if (random.nextBoolean()) {
            needed.add(Role.SHRINE);
        }
        for (Role role : needed) {
            for (Slot slot : slots) {
                if (free(slot.x(), slot.z()) && tryLot(role, slot.x(), slot.z(), slot.front())) {
                    break;
                }
            }
        }
        for (Slot slot : slots) {
            if (lots.size() >= MAX_LOTS) {
                break;
            }
            if (!free(slot.x(), slot.z()) || random.nextFloat() < 0.1f) {
                continue;
            }
            if (slot.dist() > far && random.nextFloat() < 0.35f && tryLot(Role.FARM, slot.x(), slot.z(), slot.front())) {
                continue;
            }
            if (!tryLot(Role.HOME, slot.x(), slot.z(), slot.front()) && random.nextBoolean()) {
                pending.remove(Role.HOME); // try a different home next time
            }
        }
    }

    private Candidate candidate(Role role) {
        BuildingType type = role.pick(random);
        long seed = role == Role.SHRINE ? Shrines.seed(random, new BlockPos(cx, 0, cz)) : random.nextLong();
        float w = Mth.clamp(weathering + (random.nextFloat() - 0.5f) * 0.2f, 0, 1);
        return new Candidate(type, seed, w, BuildingPlacer.blueprint(type, seed, w));
    }

    /** Puts the next building for {@code role} at this door spot if it fits; see the class comment. */
    private boolean tryLot(Role role, int x, int z, Direction front) {
        Candidate c = pending.computeIfAbsent(role, this::candidate);
        int[] box = footprint(c.blueprint(), x, z, front);
        int x0 = box[0], z0 = box[1], x1 = box[2], z1 = box[3];
        if (Math.max(Math.max(Math.abs(x0 - cx), Math.abs(x1 - cx)), Math.max(Math.abs(z0 - cz), Math.abs(z1 - cz))) > REACH) {
            return false;
        }
        for (int bx = x0 - 1; bx <= x1 + 1; bx++) {
            for (int bz = z0 - 1; bz <= z1 + 1; bz++) {
                boolean inside = bx >= x0 && bx <= x1 && bz >= z0 && bz <= z1;
                if (built.contains(key(bx, bz)) || inside && paved.contains(key(bx, bz))) {
                    return false;
                }
            }
        }
        int doorY = ground.height(x, z);
        if (ground.wet(x, z) || Math.abs(ground.height(x + front.getStepX(), z + front.getStepZ()) - doorY) > 1) {
            return false;
        }
        // Look at the ground every few blocks over the footprint, edges included.
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int sx = x0; sx <= x1 + SURVEY - 1; sx += SURVEY) {
            for (int sz = z0; sz <= z1 + SURVEY - 1; sz += SURVEY) {
                int px = Math.min(sx, x1), pz = Math.min(sz, z1);
                if (ground.wet(px, pz)) {
                    return false;
                }
                int h = ground.height(px, pz);
                lo = Math.min(lo, h);
                hi = Math.max(hi, h);
            }
        }
        if (hi - lo > maxSlope) {
            return false;
        }
        for (int bx = x0; bx <= x1; bx++) {
            for (int bz = z0; bz <= z1; bz++) {
                built.add(key(bx, bz));
            }
        }
        lots.add(new Lot(role, c.type(), c.seed(), new BlockPos(x, doorY, z), front, c.weathering()));
        pending.remove(role);
        return true;
    }

    /** The x/z box {minX, minZ, maxX, maxZ} a blueprint covers with its door spot at (x, z), facing {@code front}. */
    public static int[] footprint(Blueprint b, int x, int z, Direction front) {
        Rotation rotation = BuildingPlacer.rotation(front);
        BlockPos lo = b.min(), hi = b.max(), door = b.door();
        BlockPos a = new BlockPos(lo.getX() - door.getX(), 0, lo.getZ() - door.getZ()).rotate(rotation);
        BlockPos c = new BlockPos(hi.getX() - door.getX(), 0, hi.getZ() - door.getZ()).rotate(rotation);
        return new int[]{x + Math.min(a.getX(), c.getX()), z + Math.min(a.getZ(), c.getZ()),
                x + Math.max(a.getX(), c.getX()), z + Math.max(a.getZ(), c.getZ())};
    }

    private boolean free(int x, int z) {
        return !paved.contains(key(x, z)) && !built.contains(key(x, z));
    }

    public static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }
}
