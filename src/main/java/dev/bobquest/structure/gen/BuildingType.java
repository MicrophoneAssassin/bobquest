package dev.bobquest.structure.gen;

import dev.bobquest.Bobquest;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;
import java.util.function.Function;

/**
 * The kinds of building the generator makes. Each seed gives one building, the same every time.
 * Biome palette and chest loot come from the processor list {@code bobquest:generated/<name>},
 * written by tools/structures.py.
 */
public enum BuildingType implements StringRepresentable {
    COTTAGE(Houses::cottage, true),
    HOUSE(Houses::house, true),
    LONGHOUSE(Houses::longhouse, true),
    WATCHTOWER(Towers::watchtower, true),
    SMITHY(Houses::smithy, true),
    TAVERN(Houses::tavern, true),
    ALCHEMIST(Houses::alchemist, true),
    SHRINE(Shrines::wild, false),
    WELL(Yards::well, false),
    FIELD(Yards::field, false),
    BANDIT_CAMP(Camps::bandit, false);

    public static final Codec<BuildingType> CODEC = StringRepresentable.fromEnum(BuildingType::values);

    private final Function<RandomSource, Blueprint> generator;
    private final boolean walkIn;

    BuildingType(Function<RandomSource, Blueprint> generator, boolean walkIn) {
        this.generator = generator;
        this.walkIn = walkIn;
    }

    /** A building with a front door and rooms, as opposed to a shrine, a well, a field or a camp. */
    public boolean walkIn() {
        return walkIn;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String getSerializedName() {
        return id();
    }

    public Blueprint generate(long seed) {
        return generator.apply(RandomSource.create(seed));
    }

    public ResourceKey<StructureProcessorList> processors() {
        return ResourceKey.create(Registries.PROCESSOR_LIST, Bobquest.id("generated/" + id()));
    }

    public static BuildingType byId(String id) {
        for (BuildingType type : values()) {
            if (type.id().equals(id)) {
                return type;
            }
        }
        return null;
    }
}
