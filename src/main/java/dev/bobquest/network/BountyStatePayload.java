package dev.bobquest.network;

import java.util.List;
import java.util.Optional;

import dev.bobquest.Bobquest;
import dev.bobquest.bounty.Bounties;
import dev.bobquest.bounty.BountyData;
import dev.bobquest.bounty.BountyJob;
import dev.bobquest.region.Region;
import dev.bobquest.region.Regions;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the jobs a player is on, and, when they're at a board, what it offers.
 *
 * @param canTake how many more jobs the player may take now
 * @param open    whether to open the board's screen
 */
public record BountyStatePayload(List<Active> active, int canTake, Optional<Board> board, boolean open) implements CustomPacketPayload {
    public static final Type<BountyStatePayload> TYPE = new Type<>(Bobquest.id("bounty_state"));

    /** The newest state this client received. Only set on the client. */
    public static volatile BountyStatePayload latest = empty();

    public static BountyStatePayload empty() {
        return new BountyStatePayload(List.of(), 0, Optional.empty(), false);
    }

    public record Active(BountyJob job, int progress) {
        public boolean done() {
            return progress >= job.count();
        }
    }

    public enum Status {
        OPEN, TAKEN, PAID
    }

    public record Offer(BountyJob job, Status status) {
    }

    /**
     * @param region  its name, or empty where there are no regions
     * @param minutes real minutes until there are new jobs
     */
    public record Board(BlockPos pos, String region, int minutes, List<Offer> offers) {
    }

    public static final StreamCodec<FriendlyByteBuf, BountyStatePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeCollection(p.active, (b, a) -> {
                    BountyJob.write(b, a.job);
                    b.writeVarInt(a.progress);
                });
                buf.writeVarInt(p.canTake);
                buf.writeOptional(p.board, (b, board) -> {
                    b.writeBlockPos(board.pos);
                    b.writeUtf(board.region);
                    b.writeVarInt(board.minutes);
                    b.writeCollection(board.offers, (c, offer) -> {
                        BountyJob.write(c, offer.job);
                        c.writeEnum(offer.status);
                    });
                });
                buf.writeBoolean(p.open);
            },
            buf -> new BountyStatePayload(
                    buf.readList(b -> new Active(BountyJob.read(b), b.readVarInt())),
                    buf.readVarInt(),
                    buf.readOptional(b -> new Board(b.readBlockPos(), b.readUtf(), b.readVarInt(),
                            b.readList(c -> new Offer(BountyJob.read(c), c.readEnum(Status.class))))),
                    buf.readBoolean()));

    /** {@code board} is null when the player isn't at one. */
    public static BountyStatePayload of(ServerPlayer player, BlockPos board, boolean open) {
        BountyData data = Bounties.data(player);
        return new BountyStatePayload(data.active().stream().map(a -> new Active(a.job(), a.progress())).toList(),
                Bounties.canTake(player), Optional.ofNullable(board).map(pos -> board(player.serverLevel(), pos, data)), open);
    }

    private static Board board(ServerLevel level, BlockPos pos, BountyData data) {
        long today = Bounties.today(level);
        List<String> paid = data.paidOn(today);
        Region region = Regions.at(level, pos);
        long left = Bounties.DAY_TICKS - level.getGameTime() % Bounties.DAY_TICKS;
        return new Board(pos, region == null ? "" : Regions.name(level, region), (int) Math.ceilDiv(left, 1200L),
                Bounties.offers(level, pos, today).stream().map(job -> new Offer(job,
                        data.isOn(job) ? Status.TAKEN : paid.contains(job.id()) ? Status.PAID : Status.OPEN)).toList());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(BountyStatePayload state, IPayloadContext context) {
        latest = state;
        if (FMLEnvironment.dist.isClient()) {
            dev.bobquest.client.BountyScreen.received(state);
        }
    }
}
