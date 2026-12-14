package dev.bobquest.bounty;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

/**
 * One job as it was offered. Its id names the day, region and place in the list, so the same job
 * is the same for everyone. Kept whole by whoever takes it, so later tuning doesn't change it.
 *
 * @param pay    copper
 * @param danger kills only count in places at least this dangerous
 */
public record BountyJob(String id, BountyKind kind, int count, int pay, int danger) {
    /** Skill XP per copper of pay, before the usual bonuses. */
    static final int XP_PER_COPPER = 15;

    public static final Codec<BountyJob> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(BountyJob::id),
            BountyKind.CODEC.fieldOf("kind").forGetter(BountyJob::kind),
            Codec.INT.fieldOf("count").forGetter(BountyJob::count),
            Codec.INT.fieldOf("pay").forGetter(BountyJob::pay),
            Codec.INT.fieldOf("danger").forGetter(BountyJob::danger)
    ).apply(instance, BountyJob::new));

    public int xp() {
        return pay * XP_PER_COPPER;
    }

    /** "Kill 10 zombies". */
    public Component title() {
        return Component.translatable("bobquest.bounty." + kind.getSerializedName(), count);
    }

    public static void write(FriendlyByteBuf buf, BountyJob job) {
        buf.writeUtf(job.id);
        buf.writeEnum(job.kind);
        buf.writeVarInt(job.count);
        buf.writeVarInt(job.pay);
        buf.writeVarInt(job.danger);
    }

    public static BountyJob read(FriendlyByteBuf buf) {
        return new BountyJob(buf.readUtf(), buf.readEnum(BountyKind.class), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }
}
