package dev.bobquest.registry;

import java.util.function.Supplier;

import dev.bobquest.Bobquest;
import dev.bobquest.structure.BiomePaletteProcessor;
import dev.bobquest.structure.ChestLootProcessor;
import dev.bobquest.structure.WeatheringProcessor;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Structure processor types, used by the processor lists that tools/structures.py writes. */
public final class ModProcessors {
    private static final DeferredRegister<StructureProcessorType<?>> PROCESSORS =
            DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, Bobquest.MODID);

    public static final Supplier<StructureProcessorType<BiomePaletteProcessor>> BIOME_PALETTE =
            PROCESSORS.register("biome_palette", () -> () -> BiomePaletteProcessor.CODEC);
    public static final Supplier<StructureProcessorType<WeatheringProcessor>> WEATHERING =
            PROCESSORS.register("weathering", () -> () -> WeatheringProcessor.CODEC);
    public static final Supplier<StructureProcessorType<ChestLootProcessor>> CHEST_LOOT =
            PROCESSORS.register("chest_loot", () -> () -> ChestLootProcessor.CODEC);

    private ModProcessors() {
    }

    public static void register(IEventBus modEventBus) {
        PROCESSORS.register(modEventBus);
    }
}
