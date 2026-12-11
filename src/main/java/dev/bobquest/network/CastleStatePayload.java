package dev.bobquest.network;

import java.util.ArrayList;
import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.castle.Castle;
import dev.bobquest.castle.CastleBuilds;
import dev.bobquest.castle.CastleDecor;
import dev.bobquest.castle.CastleGoal;
import dev.bobquest.castle.CastleWing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the castle's progress, for the steward's screen and the journal's castle tab.
 * Sent on login and on every change ({@code open} 0), and when a player uses the steward's table
 * ({@code open} 1). Until the castle is found only that it exists is sent, not where.
 */
public record CastleStatePayload(int open, boolean exists, boolean found, String foundBy, BlockPos pos,
        List<WingEntry> wings, List<DecorEntry> decor) implements CustomPacketPayload {
    public static final Type<CastleStatePayload> TYPE = new Type<>(Bobquest.id("castle_state"));
    public static final int SYNC = 0;
    public static final int OPEN = 1;
    public static final CastleStatePayload EMPTY = new CastleStatePayload(SYNC, false, false, "", BlockPos.ZERO, List.of(), List.of());

    /** A wing: stages done, and the goals of the stage being worked on (none once restored, or if it can't be yet). */
    public record WingEntry(CastleWing wing, int stage, List<GoalEntry> goals) {
        public boolean restored() {
            return wing.open() && stage >= wing.stages().size();
        }
    }

    public record GoalEntry(CastleGoal.Type type, String key, ResourceLocation icon, int have, int need) {
        public ItemStack iconStack() {
            return new ItemStack(BuiltInRegistries.ITEM.get(icon));
        }
    }

    /** A furniture slot: the option in place, and for each option whether the castle owns it. */
    public record DecorEntry(CastleDecor slot, int chosen, List<Boolean> owned) {
    }

    /** The newest state this client received. Only set on the client. */
    public static volatile CastleStatePayload latest = EMPTY;

    public static final StreamCodec<FriendlyByteBuf, CastleStatePayload> STREAM_CODEC = StreamCodec.of(
            CastleStatePayload::write, CastleStatePayload::read);

    public static CastleStatePayload of(Castle castle, int open) {
        if (!castle.exists()) {
            return EMPTY;
        }
        if (!castle.found()) {
            return new CastleStatePayload(SYNC, true, false, "", BlockPos.ZERO, List.of(), List.of());
        }
        List<WingEntry> wings = new ArrayList<>();
        for (CastleWing wing : CastleWing.values()) {
            List<GoalEntry> goals = new ArrayList<>();
            CastleWing.Stage stage = castle.current(wing);
            for (int i = 0; stage != null && i < stage.goals().size(); i++) {
                CastleGoal goal = stage.goals().get(i);
                goals.add(new GoalEntry(goal.type(), goal.key(), BuiltInRegistries.ITEM.getKey(goal.icon()), castle.count(wing, i), goal.count()));
            }
            wings.add(new WingEntry(wing, castle.stage(wing), goals));
        }
        List<DecorEntry> decor = new ArrayList<>();
        for (CastleDecor slot : CastleDecor.values()) {
            List<Boolean> owned = new ArrayList<>();
            for (int i = 0; i < slot.options().size(); i++) {
                owned.add(castle.owns(slot, i));
            }
            decor.add(new DecorEntry(slot, castle.chosen(slot), owned));
        }
        return new CastleStatePayload(open, true, true, castle.foundBy(), castle.world(CastleBuilds.STEWARD), wings, decor);
    }

    private static void write(FriendlyByteBuf buf, CastleStatePayload s) {
        buf.writeVarInt(s.open);
        buf.writeBoolean(s.exists);
        buf.writeBoolean(s.found);
        buf.writeUtf(s.foundBy, 64);
        buf.writeBlockPos(s.pos);
        buf.writeVarInt(s.wings.size());
        for (WingEntry w : s.wings) {
            buf.writeEnum(w.wing());
            buf.writeVarInt(w.stage());
            buf.writeVarInt(w.goals().size());
            for (GoalEntry g : w.goals()) {
                buf.writeEnum(g.type());
                buf.writeUtf(g.key(), 64);
                buf.writeResourceLocation(g.icon());
                buf.writeVarInt(g.have());
                buf.writeVarInt(g.need());
            }
        }
        buf.writeVarInt(s.decor.size());
        for (DecorEntry d : s.decor) {
            buf.writeEnum(d.slot());
            buf.writeVarInt(d.chosen());
            buf.writeVarInt(d.owned().size());
            d.owned().forEach(buf::writeBoolean);
        }
    }

    private static CastleStatePayload read(FriendlyByteBuf buf) {
        int open = buf.readVarInt();
        boolean exists = buf.readBoolean();
        boolean found = buf.readBoolean();
        String foundBy = buf.readUtf(64);
        BlockPos pos = buf.readBlockPos();
        List<WingEntry> wings = new ArrayList<>();
        for (int n = buf.readVarInt(); n > 0; n--) {
            CastleWing wing = buf.readEnum(CastleWing.class);
            int stage = buf.readVarInt();
            List<GoalEntry> goals = new ArrayList<>();
            for (int g = buf.readVarInt(); g > 0; g--) {
                goals.add(new GoalEntry(buf.readEnum(CastleGoal.Type.class), buf.readUtf(64), buf.readResourceLocation(), buf.readVarInt(), buf.readVarInt()));
            }
            wings.add(new WingEntry(wing, stage, goals));
        }
        List<DecorEntry> decor = new ArrayList<>();
        for (int n = buf.readVarInt(); n > 0; n--) {
            CastleDecor slot = buf.readEnum(CastleDecor.class);
            int chosen = buf.readVarInt();
            List<Boolean> owned = new ArrayList<>();
            for (int o = buf.readVarInt(); o > 0; o--) {
                owned.add(buf.readBoolean());
            }
            decor.add(new DecorEntry(slot, chosen, owned));
        }
        return new CastleStatePayload(open, exists, found, foundBy, pos, wings, decor);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(CastleStatePayload state, IPayloadContext context) {
        latest = state;
        if (FMLEnvironment.dist.isClient()) {
            dev.bobquest.client.StewardScreen.received(state);
        }
    }
}
