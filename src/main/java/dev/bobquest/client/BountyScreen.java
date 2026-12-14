package dev.bobquest.client;

import java.util.ArrayList;
import java.util.List;

import dev.bobquest.bounty.BountyJob;
import dev.bobquest.discovery.Place;
import dev.bobquest.economy.Coins;
import dev.bobquest.network.BountyActionPayload;
import dev.bobquest.network.BountyActionPayload.Action;
import dev.bobquest.network.BountyStatePayload;
import dev.bobquest.network.BountyStatePayload.Status;
import dev.bobquest.network.JournalStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The bounty board's screen: the region's jobs for today with a Take button each, and below them the
 * jobs the player is on, to hand in. Giving one up is in the journal, where it can't be hit by mistake.
 * Rebuilds itself when the server sends fresh progress.
 */
public class BountyScreen extends BobquestScreen {
    static final int GREEN = 0xFF7FD67F;
    private static final int DIM_TEXT = 0xFF707070;
    private static final int ROW = 22;
    private static final int BUTTON = 62;

    private record Text(int x, int y, Component text, int color) {
    }

    private record Icon(int x, int y, ItemStack stack) {
    }

    /** What this board offers. Kept, since news of a kill comes without it. */
    private BountyStatePayload.Board board;
    private final List<Text> texts = new ArrayList<>();
    private final List<Icon> icons = new ArrayList<>();
    private int left;
    private int top;
    private int panelWidth;
    private int bottom;

    private BountyScreen(BountyStatePayload.Board board) {
        super(Component.translatable("bobquest.screen.bounty"));
        this.board = board;
    }

    /** Called when the player's jobs arrive: opens the screen, or refreshes whatever is showing them. */
    public static void received(BountyStatePayload state) {
        Minecraft minecraft = Minecraft.getInstance();
        if (state.open() && state.board().isPresent()) {
            minecraft.setScreen(new BountyScreen(state.board().get()));
        } else if (minecraft.screen instanceof BountyScreen screen) {
            screen.board = state.board().orElse(screen.board);
            screen.rebuildWidgets();
        } else if (minecraft.screen instanceof JournalScreen journal) {
            journal.jobsChanged();
        }
        if (ModList.get().isLoaded("journeymap")) {
            dev.bobquest.journal.compat.JourneyMapMarkers.refresh(JournalStatePayload.latest);
        }
    }

    @Override
    protected void init() {
        BountyStatePayload state = BountyStatePayload.latest;
        texts.clear();
        icons.clear();
        panelWidth = Math.min(width - 20, 340);
        left = (width - panelWidth) / 2;
        int rows = board.offers().size() + Math.max(1, state.active().size());
        int tall = 28 + 14 + rows * ROW + 14;
        top = Math.max(4, (height - tall) / 2);

        int y = top + 28;
        texts.add(new Text(left, y, Component.translatable("bobquest.screen.bounty.offers", board.minutes()), SkillsScreen.WHITE));
        y += 12;
        for (BountyStatePayload.Offer offer : board.offers()) {
            BountyJob job = offer.job();
            row(y, job, reward(job), offer.status() == Status.OPEN ? SkillsScreen.WHITE : DIM_TEXT);
            Button take = button(y, "bobquest.screen.bounty." + offer.status().name().toLowerCase(java.util.Locale.ROOT), Action.TAKE, job);
            take.active = offer.status() == Status.OPEN && state.canTake() > 0;
            if (offer.status() == Status.OPEN) {
                take.setTooltip(Tooltip.create(state.canTake() > 0 ? about(job) : Component.translatable("bobquest.screen.bounty.full")));
            }
            y += ROW;
        }
        y += 2;
        texts.add(new Text(left, y, Component.translatable("bobquest.screen.bounty.yours", state.canTake()), SkillsScreen.WHITE));
        y += 12;
        if (state.active().isEmpty()) {
            texts.add(new Text(left, y + 4, Component.translatable("bobquest.screen.bounty.none"), DIM_TEXT));
            y += ROW;
        }
        for (BountyStatePayload.Active active : state.active()) {
            BountyJob job = active.job();
            row(y, job, progress(active), SkillsScreen.WHITE);
            Button turnIn = button(y, job.kind().handIn() ? "bobquest.screen.bounty.hand_in" : "bobquest.screen.bounty.collect", Action.TURN_IN, job);
            turnIn.active = active.done() || job.kind().handIn();
            turnIn.setTooltip(Tooltip.create(about(job)));
            y += ROW;
        }
        bottom = y;
    }

    private void row(int y, BountyJob job, Component below, int color) {
        icons.add(new Icon(left, y + 1, job.kind().icon()));
        texts.add(new Text(left + 21, y, job.title(), color));
        texts.add(new Text(left + 21, y + 10, below, color == DIM_TEXT ? DIM_TEXT : SkillsScreen.GRAY));
    }

    private Button button(int y, String label, Action action, BountyJob job) {
        return addRenderableWidget(Button.builder(Component.translatable(label),
                        b -> PacketDistributor.sendToServer(new BountyActionPayload(action, board.pos(), job.id())))
                .bounds(left + panelWidth - BUTTON, y, BUTTON, 18).build());
    }

    /** "2s, 270 XP, danger 2+", or for a place "8s, 1080 XP, danger 2, 640 m NE". */
    static Component reward(BountyJob job) {
        MutableComponent line = Component.translatable("bobquest.screen.bounty.reward", Coins.describe(job.pay()), job.xp());
        if (job.place().isPresent()) {
            Place place = job.place().get();
            BlockPos pos = place.approximatePos();
            return line.append(Component.translatable("bobquest.screen.bounty.place", job.danger(),
                    JournalScreen.where(place.dimension().location(), pos.getX(), pos.getZ())));
        }
        return job.kind().kill() && job.danger() > 1
                ? line.append(Component.translatable("bobquest.screen.bounty.danger", job.danger())) : line;
    }

    /** The reward after how far the job is, e.g. "3 / 10: 2s, 270 XP". */
    static Component progress(BountyStatePayload.Active active) {
        if (active.job().place().isPresent()) {
            return reward(active.job());
        }
        return Component.translatable("bobquest.screen.bounty.progress", active.progress(), active.job().count(), reward(active.job()));
    }

    /** What counts for the job and which skill gets the XP. */
    static Component about(BountyJob job) {
        if (job.place().isPresent()) {
            return Component.translatable("bobquest.screen.bounty.about_place");
        }
        return job.kind().kill() ? Component.translatable("bobquest.screen.bounty.about_kill", job.danger())
                : Component.translatable("bobquest.screen.bounty.about_items", Component.translatable("skill.bobquest." + job.kind().skill().id()));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        backing(graphics, left - 8, top - 6, left + panelWidth + 8, bottom + 4);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, top, SkillsScreen.GOLD);
        graphics.drawCenteredString(font, Component.literal(board.region()), width / 2, top + 12, SkillsScreen.GRAY);
        for (Icon icon : icons) {
            graphics.renderItem(icon.stack(), icon.x(), icon.y());
        }
        for (Text text : texts) {
            graphics.drawString(font, text.text(), text.x(), text.y(), text.color());
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
