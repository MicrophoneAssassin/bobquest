package dev.bobquest.structure;

import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.bobquest.registry.ModProcessors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
 * Re-materials a build for the biome it lands in. Builders use oak and cobblestone; each palette
 * names the biomes it covers and the word swaps it makes there (see {@link BlockSwaps}). The first
 * palette whose biomes contain the biome at the piece's origin wins, so the whole piece gets one look.
 */
public class BiomePaletteProcessor extends StructureProcessor {
    public record Palette(HolderSet<Biome> biomes, Map<String, String> swaps) {
        public static final Codec<Palette> CODEC = RecordCodecBuilder.create(i -> i.group(
                RegistryCodecs.homogeneousList(Registries.BIOME).fieldOf("biomes").forGetter(Palette::biomes),
                Codec.unboundedMap(Codec.STRING, Codec.STRING).fieldOf("swaps").forGetter(Palette::swaps)
        ).apply(i, Palette::new));
    }

    public static final MapCodec<BiomePaletteProcessor> CODEC = Palette.CODEC.listOf().fieldOf("palettes")
            .xmap(BiomePaletteProcessor::new, p -> p.palettes);

    private final List<Palette> palettes;

    public BiomePaletteProcessor(List<Palette> palettes) {
        this.palettes = palettes;
    }

    /** The palette for a biome, or null when no palette covers it. */
    public Palette paletteFor(Holder<Biome> biome) {
        for (Palette palette : palettes) {
            if (palette.biomes().contains(biome)) {
                return palette;
            }
        }
        return null;
    }

    @Override
    public List<StructureBlockInfo> finalizeProcessing(ServerLevelAccessor level, BlockPos offset, BlockPos pos,
            List<StructureBlockInfo> originals, List<StructureBlockInfo> processed, StructurePlaceSettings settings) {
        Holder<Biome> biome = level.getUncachedNoiseBiome(QuartPos.fromBlock(offset.getX()), QuartPos.fromBlock(offset.getY()),
                QuartPos.fromBlock(offset.getZ()));
        Palette palette = paletteFor(biome);
        if (palette == null) {
            return processed;
        }
        return processed.stream().map(info -> {
            BlockState swapped = BlockSwaps.swap(info.state(), palette.swaps());
            return swapped == info.state() ? info : new StructureBlockInfo(info.pos(), swapped, info.nbt());
        }).toList();
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModProcessors.BIOME_PALETTE.get();
    }
}
