package dev.bobquest.castle;

import java.util.List;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Furniture slots: preset spots in a restored wing where the group picks between a few options.
 * The first option of each comes with the wing; the others are bought once with coins and can
 * then be switched to for free. The spots are in {@link CastleBuilds#decor} and {@link CastleRooms#decor}.
 */
public enum CastleDecor {
    BANNERS(CastleWing.GATEHOUSE,
            new Option("red", Blocks.RED_WALL_BANNER, 0),
            new Option("blue", Blocks.BLUE_WALL_BANNER, 27),
            new Option("green", Blocks.GREEN_WALL_BANNER, 27),
            new Option("yellow", Blocks.YELLOW_WALL_BANNER, 27),
            new Option("purple", Blocks.PURPLE_WALL_BANNER, 27),
            new Option("black", Blocks.BLACK_WALL_BANNER, 27),
            new Option("white", Blocks.WHITE_WALL_BANNER, 27)),
    LIGHTS(CastleWing.GATEHOUSE,
            new Option("lantern", Blocks.LANTERN, 0),
            new Option("soul_lantern", Blocks.SOUL_LANTERN, 54)),
    HALL_BANNERS(CastleWing.HALL,
            new Option("red", Blocks.RED_WALL_BANNER, 0),
            new Option("blue", Blocks.BLUE_WALL_BANNER, 27),
            new Option("green", Blocks.GREEN_WALL_BANNER, 27),
            new Option("yellow", Blocks.YELLOW_WALL_BANNER, 27),
            new Option("purple", Blocks.PURPLE_WALL_BANNER, 27),
            new Option("black", Blocks.BLACK_WALL_BANNER, 27),
            new Option("white", Blocks.WHITE_WALL_BANNER, 27)),
    HALL_CARPET(CastleWing.HALL,
            new Option("red", Blocks.RED_CARPET, 0),
            new Option("blue", Blocks.BLUE_CARPET, 27),
            new Option("green", Blocks.GREEN_CARPET, 27),
            new Option("yellow", Blocks.YELLOW_CARPET, 27),
            new Option("purple", Blocks.PURPLE_CARPET, 27),
            new Option("black", Blocks.BLACK_CARPET, 27),
            new Option("white", Blocks.WHITE_CARPET, 27)),
    CHAPEL_GLASS(CastleWing.CHAPEL,
            new Option("clear", Blocks.GLASS_PANE, 0),
            new Option("yellow", Blocks.YELLOW_STAINED_GLASS_PANE, 54),
            new Option("light_blue", Blocks.LIGHT_BLUE_STAINED_GLASS_PANE, 54),
            new Option("blue", Blocks.BLUE_STAINED_GLASS_PANE, 54),
            new Option("red", Blocks.RED_STAINED_GLASS_PANE, 54),
            new Option("purple", Blocks.PURPLE_STAINED_GLASS_PANE, 54),
            new Option("green", Blocks.GREEN_STAINED_GLASS_PANE, 54)),
    LIBRARY_CARPET(CastleWing.LIBRARY,
            new Option("blue", Blocks.BLUE_CARPET, 0),
            new Option("red", Blocks.RED_CARPET, 27),
            new Option("green", Blocks.GREEN_CARPET, 27),
            new Option("yellow", Blocks.YELLOW_CARPET, 27),
            new Option("purple", Blocks.PURPLE_CARPET, 27),
            new Option("black", Blocks.BLACK_CARPET, 27),
            new Option("white", Blocks.WHITE_CARPET, 27)),
    FORGE_LIGHTS(CastleWing.FORGE,
            new Option("lantern", Blocks.LANTERN, 0),
            new Option("soul_lantern", Blocks.SOUL_LANTERN, 54)),
    TREASURE(CastleWing.TREASURY,
            new Option("gold", Blocks.GOLD_BLOCK, 0),
            new Option("emerald", Blocks.EMERALD_BLOCK, 81),
            new Option("diamond", Blocks.DIAMOND_BLOCK, 162));

    /** {@code cost} is in copper. */
    public record Option(String id, Block block, int cost) {
    }

    private final CastleWing wing;
    private final List<Option> options;

    CastleDecor(CastleWing wing, Option... options) {
        this.wing = wing;
        this.options = List.of(options);
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public CastleWing wing() {
        return wing;
    }

    public List<Option> options() {
        return options;
    }

    public Option option(int index) {
        return options.get(index);
    }

    /** The option's place in the list, or 0 (the free one) if there's none by that id. */
    public int indexOf(String optionId) {
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).id().equals(optionId)) {
                return i;
            }
        }
        return 0;
    }
}
