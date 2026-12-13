package dev.bobquest.artifact;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mojang.serialization.Codec;

import dev.bobquest.castle.Castle;
import dev.bobquest.discovery.Place;
import dev.bobquest.perk.PerkSupport;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The search for the artifacts, shared by the whole server and saved with the overworld: how many
 * likely places were searched for each one, and where one is between being found and standing on its
 * pedestal. Which ones stand there is {@link Castle}'s to know.
 */
public final class ArtifactHunt extends SavedData {
    private static final String NAME = "bobquest_artifacts";
    private static final Codec<List<Place>> PLACES = Place.CODEC.listOf();
    /** The chance in the first likely place; it grows by as much with every place searched in vain. */
    public static final double CHANCE = 0.2;
    /** The place that surely holds it, however unlucky the group was. */
    public static final int SURE_AFTER = (int) Math.round(1 / CHANCE);
    /** A found artifact nobody online has carried for this long, counted while anyone is online, is lost. */
    public static final int LOST_SECONDS = 10 * 60 * 60;

    /** One artifact's search. Change it only through the methods of the hunt, so that it gets saved. */
    private static final class Trail {
        /** Likely places already searched; each counts once. */
        final Set<Place> searched = new HashSet<>();
        /** Places searched in vain since it was last out there. */
        int misses;
        /** Where it was found, or null while it's still out there. */
        Place foundAt;
        /** Who carried it last, or empty. */
        String holder = "";
        /** Where it lies on the ground, or null. */
        GlobalPos lying;
        int secondsMissing;
    }

    private final Map<Artifact, Trail> trails = new EnumMap<>(Artifact.class);

    public static ArtifactHunt get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(ArtifactHunt::new, ArtifactHunt::load), NAME);
    }

    private Trail trail(Artifact artifact) {
        return trails.computeIfAbsent(artifact, a -> new Trail());
    }

    /** Whether it has been found and is on its way to the castle. */
    public boolean isOut(Artifact artifact) {
        return trail(artifact).foundAt != null;
    }

    public int misses(Artifact artifact) {
        return trail(artifact).misses;
    }

    /**
     * The group searched a likely place. Returns whether the artifact was there, in which case everyone
     * is told and the caller must hand it over. A place counts once; nothing happens without a castle to
     * bring it to, or when it has been found already.
     */
    public static boolean search(ServerLevel level, Artifact artifact, Place place) {
        MinecraftServer server = level.getServer();
        Castle castle = Castle.get(server);
        ArtifactHunt hunt = get(server);
        Trail trail = hunt.trail(artifact);
        if (!castle.exists() || castle.has(artifact) || trail.foundAt != null || !trail.searched.add(place)) {
            return false;
        }
        hunt.setDirty();
        if (!PerkSupport.roll(level.getRandom(), CHANCE * (trail.misses + 1))) {
            trail.misses++;
            return false;
        }
        trail.foundAt = place;
        server.getPlayerList().broadcastSystemMessage(Component.translatable("bobquest.artifact.found", artifact.displayName(),
                place.name().copy().withStyle(ChatFormatting.GOLD)).withStyle(ChatFormatting.YELLOW), false);
        server.getPlayerList().broadcastSystemMessage(Component.translatable("bobquest.artifact.bring").withStyle(ChatFormatting.GRAY), false);
        return true;
    }

    /** The same for a place where a mob may carry it: if this one did, it now lies where the mob fell. */
    public static void searchBody(ServerLevel level, Artifact artifact, Place place, Entity body) {
        if (search(level, artifact, place)) {
            ItemEntity item = new ItemEntity(level, body.getX(), body.getY() + 0.5, body.getZ(), new ItemStack(artifact.item()));
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
        }
    }

    /** For testing: the next new place surely holds it. */
    public void makeSure(Artifact artifact) {
        reset(artifact);
        trail(artifact).misses = SURE_AFTER - 1;
    }

    /** Starts the search over, with every place worth searching again. Also when it reaches its pedestal. */
    public void reset(Artifact artifact) {
        trails.remove(artifact);
        setDirty();
    }

    // ---- On its way ----

    /** Once a second while anyone is online: who carries it, or how long nobody has. */
    public void follow(MinecraftServer server, Artifact artifact, int seconds) {
        Trail trail = trail(artifact);
        if (trail.foundAt == null) {
            return;
        }
        setDirty();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (ArtifactCarrying.carries(player, artifact)) {
                trail.holder = player.getGameProfile().getName();
                trail.lying = null;
                trail.secondsMissing = 0;
                return;
            }
        }
        trail.secondsMissing += seconds;
        if (trail.secondsMissing >= LOST_SECONDS) {
            lose(server, artifact);
        }
    }

    void lies(Artifact artifact, Level level, BlockPos pos) {
        Trail trail = trail(artifact);
        if (trail.foundAt != null) {
            trail.lying = GlobalPos.of(level.dimension(), pos.immutable());
            setDirty();
        }
    }

    /**
     * It's gone: it can be found again, surely in the next new place of the right kind. Should the old
     * one turn up after all it still works; whichever comes home first gets the pedestal.
     */
    public void lose(MinecraftServer server, Artifact artifact) {
        if (!isOut(artifact)) {
            return;
        }
        Trail trail = trail(artifact);
        trail.foundAt = null;
        trail.holder = "";
        trail.lying = null;
        trail.secondsMissing = 0;
        trail.misses = SURE_AFTER - 1;
        setDirty();
        server.getPlayerList().broadcastSystemMessage(Component.translatable("bobquest.artifact.lost", artifact.displayName())
                .withStyle(ChatFormatting.RED), false);
    }

    /** What an empty pedestal says: where its artifact is if it was found, or the riddle and how the search goes. */
    public Component inscription(Artifact artifact) {
        Trail trail = trail(artifact);
        if (trail.foundAt == null) {
            Component riddle = Component.translatable("bobquest.artifact.empty", artifact.riddle());
            return trail.misses == 0 ? riddle : Component.translatable("bobquest.artifact.empty_searched", riddle, trail.misses);
        }
        if (trail.lying != null) {
            BlockPos p = trail.lying.pos();
            return Component.translatable("bobquest.artifact.lying", artifact.displayName(), trail.foundAt.name(),
                    p.getX(), p.getY(), p.getZ(), Place.name(trail.lying.dimension().location()));
        }
        return trail.holder.isEmpty()
                ? Component.translatable("bobquest.artifact.out", artifact.displayName(), trail.foundAt.name())
                : Component.translatable("bobquest.artifact.out_with", artifact.displayName(), trail.foundAt.name(), trail.holder);
    }

    // ---- Saving ----

    public static ArtifactHunt load(CompoundTag tag, HolderLookup.Provider registries) {
        ArtifactHunt hunt = new ArtifactHunt();
        for (Artifact artifact : Artifact.values()) {
            if (!tag.contains(artifact.id(), Tag.TAG_COMPOUND)) {
                continue;
            }
            CompoundTag t = tag.getCompound(artifact.id());
            Trail trail = hunt.trail(artifact);
            PLACES.parse(NbtOps.INSTANCE, t.get("searched")).result().ifPresent(trail.searched::addAll);
            trail.misses = t.getInt("misses");
            trail.foundAt = t.contains("found_at") ? Place.CODEC.parse(NbtOps.INSTANCE, t.get("found_at")).result().orElse(null) : null;
            trail.holder = t.getString("holder");
            trail.lying = t.contains("lying") ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, t.get("lying")).result().orElse(null) : null;
            trail.secondsMissing = t.getInt("missing");
        }
        return hunt;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        trails.forEach((artifact, trail) -> {
            CompoundTag t = new CompoundTag();
            t.put("searched", PLACES.encodeStart(NbtOps.INSTANCE, List.copyOf(trail.searched)).getOrThrow());
            t.putInt("misses", trail.misses);
            if (trail.foundAt != null) {
                t.put("found_at", Place.CODEC.encodeStart(NbtOps.INSTANCE, trail.foundAt).getOrThrow());
            }
            t.putString("holder", trail.holder);
            if (trail.lying != null) {
                t.put("lying", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, trail.lying).getOrThrow());
            }
            t.putInt("missing", trail.secondsMissing);
            tag.put(artifact.id(), t);
        });
        return tag;
    }
}
