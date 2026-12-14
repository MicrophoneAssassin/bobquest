package dev.bobquest.registry;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import dev.bobquest.Bobquest;
import dev.bobquest.alchemy.AlchemyData;
import dev.bobquest.cooking.CookingData;
import dev.bobquest.discovery.DiscoveryData;
import dev.bobquest.economy.ExchangeData;
import dev.bobquest.gear.Unique;
import dev.bobquest.journal.PagesData;
import dev.bobquest.skill.PlacedBlocks;
import dev.bobquest.skill.SkillData;
import net.neoforged.bus.api.IEventBus;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Bobquest.MODID);

    /**
     * Player skill XP and perks. copyOnDeath = no death penalty. Synced only to the
     * player it belongs to, so speed perks also apply on their client.
     * After changing it in place, call {@code player.syncData(SKILLS.get())}.
     */
    public static final Supplier<AttachmentType<SkillData>> SKILLS = ATTACHMENTS.register("skills",
            () -> AttachmentType.builder(SkillData::new)
                    .serialize(SkillData.CODEC)
                    .copyOnDeath()
                    .sync(ModAttachments::syncsToOwner, SkillData.STREAM_CODEC)
                    .build());

    /** Ingredients a player has learned and potion kinds they have brewed. Kept on death, synced to its owner. */
    public static final Supplier<AttachmentType<AlchemyData>> ALCHEMY = ATTACHMENTS.register("alchemy",
            () -> AttachmentType.builder(AlchemyData::new)
                    .serialize(AlchemyData.CODEC)
                    .copyOnDeath()
                    .sync(ModAttachments::syncsToOwner, AlchemyData.STREAM_CODEC)
                    .build());

    /** Meals a player has cooked and their current meal buffs. Kept on death; only the server needs it. */
    public static final Supplier<AttachmentType<CookingData>> COOKING = ATTACHMENTS.register("cooking",
            () -> AttachmentType.builder(CookingData::new)
                    .serialize(CookingData.CODEC)
                    .copyOnDeath()
                    .build());

    /** Emeralds sold at coin exchanges today. Kept on death so dying doesn't reset the daily cap. */
    public static final Supplier<AttachmentType<ExchangeData>> EXCHANGE = ATTACHMENTS.register("exchange",
            () -> AttachmentType.builder(ExchangeData::new)
                    .serialize(ExchangeData.CODEC)
                    .copyOnDeath()
                    .build());

    /** Bounty board jobs a player is on. Kept on death; the client gets them in BountyStatePayload. */
    public static final Supplier<AttachmentType<dev.bobquest.bounty.BountyData>> BOUNTIES = ATTACHMENTS.register("bounties",
            () -> AttachmentType.builder(dev.bobquest.bounty.BountyData::new)
                    .serialize(dev.bobquest.bounty.BountyData.CODEC)
                    .copyOnDeath()
                    .build());

    /** Places a player has discovered. Kept on death; only the server needs it until the map exists. */
    public static final Supplier<AttachmentType<DiscoveryData>> DISCOVERY = ATTACHMENTS.register("discovery",
            () -> AttachmentType.builder(DiscoveryData::new)
                    .serialize(DiscoveryData.CODEC)
                    .copyOnDeath()
                    .build());

    /** A player's own map pins and notes. Kept on death; the client gets them in JournalPagesPayload. */
    public static final Supplier<AttachmentType<PagesData>> PAGES = ATTACHMENTS.register("pages",
            () -> AttachmentType.builder(PagesData::new)
                    .serialize(PagesData.CODEC)
                    .copyOnDeath()
                    .build());

    /** Uniques a player has found in stashes and dungeons, so that they find the others first. Kept on death. */
    public static final Supplier<AttachmentType<Set<Unique>>> UNIQUES = ATTACHMENTS.register("uniques",
            () -> AttachmentType.<Set<Unique>>builder(() -> EnumSet.noneOf(Unique.class))
                    .serialize(Unique.CODEC.listOf().xmap(
                            list -> list.isEmpty() ? EnumSet.noneOf(Unique.class) : EnumSet.copyOf(list), List::copyOf))
                    .copyOnDeath()
                    .build());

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

    /**
     * Skill data goes only to its own player. GameTest mock players have a fake connection
     * that refuses mod payloads, so they are skipped.
     */
    private static boolean syncsToOwner(IAttachmentHolder holder, ServerPlayer to) {
        return holder == to && to.connection != null && to.connection.hasChannel(SyncAttachmentsPayload.TYPE);
    }
}
