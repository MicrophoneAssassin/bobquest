package dev.bobquest.registry;

import dev.bobquest.Bobquest;
import dev.bobquest.skill.SkillXp;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

public final class ModDataMaps {
    /** data/bobquest/data_maps/block/block_xp.json: which blocks give which skill XP. */
    public static final DataMapType<Block, SkillXp> BLOCK_XP =
            DataMapType.builder(Bobquest.id("block_xp"), Registries.BLOCK, SkillXp.CODEC).build();

    private ModDataMaps() {
    }

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(BLOCK_XP);
    }
}
