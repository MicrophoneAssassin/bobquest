package dev.bobquest.structure;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.bobquest.registry.ModProcessors;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.neoforge.common.Tags;

/**
 * Ages a build by a random amount between {@code min} and {@code max}, picked once per piece, so
 * the same build turns up anywhere from nearly intact to badly ruined. At intensity {@code w} each
 * stone block has chance {@code w} to turn mossy or cracked, and each window or light chance
 * {@code w / 2} to be gone. Everything is seeded by the world seed and position, so a piece that
 * spans several chunks ages the same way in each of them.
 */
public class WeatheringProcessor extends StructureProcessor {
    public static final MapCodec<WeatheringProcessor> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0, 1).fieldOf("min").forGetter(p -> p.min),
            Codec.floatRange(0, 1).fieldOf("max").forGetter(p -> p.max)
    ).apply(i, WeatheringProcessor::new));

    /** Word swaps for aged stone; for each block the first that applies is tried, with a mossy or cracked pick. */
    private static final String[][] AGED = {
            {"cobblestone", "mossy_cobblestone"},
            {"stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks"},
            {"stone_brick", "mossy_stone_brick"},
            {"deepslate_bricks", "cracked_deepslate_bricks"},
            {"deepslate_tiles", "cracked_deepslate_tiles"},
            {"polished_blackstone_bricks", "cracked_polished_blackstone_bricks"},
            {"nether_bricks", "cracked_nether_bricks"},
    };

    private final float min;
    private final float max;

    public WeatheringProcessor(float min, float max) {
        this.min = Math.min(min, max);
        this.max = Math.max(min, max);
    }

    /** How weathered the piece placed at {@code offset} is. */
    public float intensity(long seed, BlockPos offset) {
        RandomSource random = RandomSource.create(seed ^ Mth.getSeed(offset));
        return Mth.lerp(random.nextFloat(), min, max);
    }

    @Override
    public List<StructureBlockInfo> finalizeProcessing(ServerLevelAccessor level, BlockPos offset, BlockPos pos,
            List<StructureBlockInfo> originals, List<StructureBlockInfo> processed, StructurePlaceSettings settings) {
        long seed = level.getLevel().getSeed();
        float intensity = intensity(seed, offset);
        if (intensity <= 0) {
            return processed;
        }
        List<StructureBlockInfo> result = new ArrayList<>(processed.size());
        for (StructureBlockInfo info : processed) {
            RandomSource random = RandomSource.create(seed ^ Mth.getSeed(info.pos()) ^ 0x5EA50FL);
            BlockState aged = age(info.state(), intensity, random);
            result.add(aged == info.state() ? info : new StructureBlockInfo(info.pos(), aged, aged.hasBlockEntity() ? info.nbt() : null));
        }
        return result;
    }

    /** The block after weathering at the given intensity. */
    public static BlockState age(BlockState state, float intensity, RandomSource random) {
        if (isFragile(state)) {
            return random.nextFloat() < intensity / 2 ? Blocks.AIR.defaultBlockState() : state;
        }
        for (String[] aged : AGED) {
            String to = aged[1 + random.nextInt(aged.length - 1)];
            var swapped = BlockSwaps.swapWord(state, aged[0], to);
            if (swapped.isPresent()) {
                return random.nextFloat() < intensity ? swapped.get() : state;
            }
        }
        return state;
    }

    private static boolean isFragile(BlockState state) {
        return state.is(BlockTags.IMPERMEABLE) || state.is(Tags.Blocks.GLASS_PANES)
                || state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH) || state.is(Blocks.LANTERN);
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModProcessors.WEATHERING.get();
    }
}
