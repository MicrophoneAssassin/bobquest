package dev.bobquest.journal;

import java.util.Locale;

import com.mojang.serialization.Codec;

import net.minecraft.core.Holder;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;

/** The colors a pin can have: the banner it gets on maps. Red, green and light blue mean the castle, towns and waystones. */
public enum PinColor implements StringRepresentable {
    YELLOW(MapDecorationTypes.YELLOW_BANNER, 0xFFFFE060),
    ORANGE(MapDecorationTypes.ORANGE_BANNER, 0xFFFFA040),
    PINK(MapDecorationTypes.PINK_BANNER, 0xFFFFA0C0),
    PURPLE(MapDecorationTypes.PURPLE_BANNER, 0xFFC080FF),
    BLUE(MapDecorationTypes.BLUE_BANNER, 0xFF8098FF),
    WHITE(MapDecorationTypes.WHITE_BANNER, 0xFFFFFFFF);

    public static final Codec<PinColor> CODEC = StringRepresentable.fromEnum(PinColor::values);

    private final Holder<MapDecorationType> icon;
    private final int textColor;

    PinColor(Holder<MapDecorationType> icon, int textColor) {
        this.icon = icon;
        this.textColor = textColor;
    }

    public Holder<MapDecorationType> icon() {
        return icon;
    }

    /** The color of the pin's name in the journal, light enough to read on the dark window. */
    public int textColor() {
        return textColor;
    }

    public PinColor next() {
        return values()[(ordinal() + 1) % values().length];
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
