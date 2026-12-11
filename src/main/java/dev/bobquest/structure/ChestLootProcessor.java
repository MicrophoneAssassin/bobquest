package dev.bobquest.structure;

import java.util.List;

import com.mojang.serialization.MapCodec;

import dev.bobquest.registry.ModProcessors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Fills the empty chests and barrels of a build with a loot table, so builders only place empty
 * containers. A container that already holds items or a loot table is left as built.
 */
public class ChestLootProcessor extends StructureProcessor {
    public static final MapCodec<ChestLootProcessor> CODEC = ResourceKey.codec(Registries.LOOT_TABLE).fieldOf("loot_table")
            .xmap(ChestLootProcessor::new, p -> p.lootTable);

    private final ResourceKey<LootTable> lootTable;

    public ChestLootProcessor(ResourceKey<LootTable> lootTable) {
        this.lootTable = lootTable;
    }

    @Override
    public List<StructureBlockInfo> finalizeProcessing(ServerLevelAccessor level, BlockPos offset, BlockPos pos,
            List<StructureBlockInfo> originals, List<StructureBlockInfo> processed, StructurePlaceSettings settings) {
        long seed = level.getLevel().getSeed();
        return processed.stream().map(info -> fill(info, seed)).toList();
    }

    private StructureBlockInfo fill(StructureBlockInfo info, long seed) {
        if (!isContainer(info.state()) || !isEmpty(info.nbt())) {
            return info;
        }
        CompoundTag nbt = info.nbt() == null ? new CompoundTag() : info.nbt().copy();
        nbt.remove("Items");
        nbt.putString("LootTable", lootTable.location().toString());
        nbt.putLong("LootTableSeed", seed ^ Mth.getSeed(info.pos()));
        return new StructureBlockInfo(info.pos(), info.state(), nbt);
    }

    public static boolean isContainer(BlockState state) {
        return state.getBlock() instanceof ChestBlock || state.getBlock() instanceof BarrelBlock;
    }

    private static boolean isEmpty(CompoundTag nbt) {
        return nbt == null || !nbt.contains("LootTable") && nbt.getList("Items", Tag.TAG_COMPOUND).isEmpty();
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModProcessors.CHEST_LOOT.get();
    }
}
