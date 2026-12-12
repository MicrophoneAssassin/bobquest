package dev.bobquest.network;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import dev.bobquest.Bobquest;
import net.minecraft.Util;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Server to client: a party member (or the player) pinged something. {@code entity} is the id of the
 * entity to follow, or {@link PingActionPayload#NO_ENTITY}; {@code pos} is where it was.
 */
public record PingPayload(UUID owner, ResourceKey<Level> dimension, Vec3 pos, int entity, Component label, boolean hostile)
        implements CustomPacketPayload {
    public static final Type<PingPayload> TYPE = new Type<>(Bobquest.id("ping"));

    /** How long a ping shows, in milliseconds. */
    private static final long LIFETIME = 10_000;

    public static final StreamCodec<RegistryFriendlyByteBuf, PingPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                UUIDUtil.STREAM_CODEC.encode(buf, p.owner);
                buf.writeResourceKey(p.dimension);
                buf.writeVec3(p.pos);
                buf.writeVarInt(p.entity);
                ComponentSerialization.STREAM_CODEC.encode(buf, p.label);
                buf.writeBoolean(p.hostile);
            },
            buf -> new PingPayload(UUIDUtil.STREAM_CODEC.decode(buf), buf.readResourceKey(Registries.DIMENSION), buf.readVec3(),
                    buf.readVarInt(), ComponentSerialization.STREAM_CODEC.decode(buf), buf.readBoolean()));

    /** A ping this client is showing. */
    public static final class Shown {
        public final PingPayload ping;
        private final long until = Util.getMillis() + LIFETIME;
        /** Whether this client has seen the pinged entity, so it can tell when it's gone. */
        public boolean seen;

        private Shown(PingPayload ping) {
            this.ping = ping;
        }

        public boolean expired() {
            return Util.getMillis() > until;
        }
    }

    /** Each player's newest ping. Only used on the client's main thread. */
    public static final Map<UUID, Shown> SHOWN = new LinkedHashMap<>();

    void show() {
        SHOWN.put(owner, new Shown(this));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
