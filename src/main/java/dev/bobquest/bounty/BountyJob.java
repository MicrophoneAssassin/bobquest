package dev.bobquest.bounty;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.bobquest.discovery.Place;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

/**
 * One job as it was offered. Its id names the day, region and place in the list, so the same job
 * is the same for everyone. Kept whole by whoever takes it, so later tuning doesn't change it.
 *
 * @param pay    copper
 * @param danger kills only count in places at least this dangerous; for a place to clear, how dangerous it is
 * @param place  the place to clear, for {@link BountyKind#PLACE}
 */
public record BountyJob(String id, BountyKind kind, int count, int pay, int danger, Optional<Place> place) {
    /** Skill XP per copper of pay, before the usual bonuses. */
    static final int XP_PER_COPPER = 15;

    public BountyJob(String id, BountyKind kind, int count, int pay, int danger) {
        this(id, kind, count, pay, danger, Optional.empty());
    }

    public static final Codec<BountyJob> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(BountyJob::id),
            BountyKind.CODEC.fieldOf("kind").forGetter(BountyJob::kind),
            Codec.INT.fieldOf("count").forGetter(BountyJob::count),
            Codec.INT.fieldOf("pay").forGetter(BountyJob::pay),
            Codec.INT.fieldOf("danger").forGetter(BountyJob::danger),
            Place.CODEC.optionalFieldOf("place").forGetter(BountyJob::place)
    ).apply(instance, BountyJob::new));

    public int xp() {
        return pay * XP_PER_COPPER;
    }

    /** "Kill 10 zombies", or "Clear this place: Bandit Camp". */
    public Component title() {
        if (place.isPresent()) {
            return Component.translatable("bobquest.bounty.place", place.get().name());
        }
        return Component.translatable("bobquest.bounty." + kind.getSerializedName(), count);
    }

    public static void write(FriendlyByteBuf buf, BountyJob job) {
        buf.writeUtf(job.id);
        buf.writeEnum(job.kind);
        buf.writeVarInt(job.count);
        buf.writeVarInt(job.pay);
        buf.writeVarInt(job.danger);
        buf.writeOptional(job.place, (b, place) -> {
            b.writeResourceKey(place.dimension());
            b.writeResourceLocation(place.structure());
            b.writeLong(place.startChunk());
        });
    }

    public static BountyJob read(FriendlyByteBuf buf) {
        return new BountyJob(buf.readUtf(), buf.readEnum(BountyKind.class), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readOptional(b -> new Place(b.readResourceKey(Registries.DIMENSION), b.readResourceLocation(), b.readLong())));
    }
}
