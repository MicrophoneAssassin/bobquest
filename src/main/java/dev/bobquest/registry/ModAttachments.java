package dev.bobquest.registry;

import java.util.function.Supplier;

import dev.bobquest.Bobquest;
import dev.bobquest.skill.PlacedBlocks;
import dev.bobquest.skill.SkillData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Bobquest.MODID);

    /** Player skill XP. copyOnDeath = no death penalty. */
    public static final Supplier<AttachmentType<SkillData>> SKILLS = ATTACHMENTS.register("skills",
            () -> AttachmentType.builder(SkillData::new).serialize(SkillData.CODEC).copyOnDeath().build());

    /** Per-chunk record of player-placed and fluid-made blocks. */
    public static final Supplier<AttachmentType<PlacedBlocks>> PLACED_BLOCKS = ATTACHMENTS.register("placed_blocks",
            () -> AttachmentType.builder(PlacedBlocks::new)
                    .serialize(PlacedBlocks.CODEC, placed -> !placed.isEmpty())
                    .build());

    private ModAttachments() {
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }
}
