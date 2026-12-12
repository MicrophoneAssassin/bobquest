package dev.bobquest.client;

import java.util.ArrayList;
import java.util.List;

import dev.bobquest.castle.CastleDecor;
import dev.bobquest.castle.CastleGoal;
import dev.bobquest.castle.CastleWing;
import dev.bobquest.network.CastleActionPayload;
import dev.bobquest.network.CastleActionPayload.Action;
import dev.bobquest.network.CastleStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The steward's screen. Left: the castle's wings and how far each is. Right: the picked wing's
 * current goals with a Deliver button, or, once it's restored, what it gives and its furniture.
 * Rebuilds itself when the server sends fresh progress.
 */
public class StewardScreen extends Screen {
    private static final int GREEN = 0xFF7FD67F;
    private static final int DIM_TEXT = 0xFF707070;
    private static final int ROW = 18;
    /** The wing last looked at, kept between openings. */
    private static CastleWing selected = CastleWing.GATEHOUSE;

    private record Text(int x, int y, FormattedCharSequence text, int color) {
        Text(int x, int y, Component text, int color) {
            this(x, y, text.getVisualOrderText(), color);
        }
    }

    private record Icon(int x, int y, ItemStack stack) {
    }

    private CastleStatePayload state = CastleStatePayload.EMPTY;
    private final List<Text> texts = new ArrayList<>();
    private final List<Icon> icons = new ArrayList<>();
    private int top;
    private int left;
    private int panelWidth;
    /** Where the longer of the two columns ends. */
    private int bottom;

    public StewardScreen() {
        super(Component.translatable("bobquest.screen.steward"));
    }

    /** Called when the castle's state arrives: opens the screen, or refreshes whatever is showing it. */
    public static void received(CastleStatePayload state) {
        Minecraft minecraft = Minecraft.getInstance();
        if (state.open() == CastleStatePayload.OPEN) {
            minecraft.setScreen(new StewardScreen());
        } else if (minecraft.screen instanceof StewardScreen screen) {
            if (state.found()) {
                screen.rebuildWidgets();
            } else {
                screen.onClose();
            }
        } else if (minecraft.screen instanceof JournalScreen journal) {
            journal.castleChanged();
        }
    }

    @Override
    protected void init() {
        state = CastleStatePayload.latest;
        texts.clear();
        icons.clear();
        int total = Math.min(width - 20, 400);
        int listWidth = 110;
        left = (width - total) / 2;
        panelWidth = total;
        int right = left + listWidth + 16;
        int colWidth = total - listWidth - 16;
        top = Math.max(40, height / 2 - 90);

        int y = top;
        int wingEnd = top;
        for (CastleStatePayload.WingEntry entry : state.wings()) {
            Button b = addRenderableWidget(Button.builder(entry.wing().displayName(), x -> {
                        selected = entry.wing();
                        rebuildWidgets();
                    })
                    .bounds(left, y, listWidth, 20)
                    .tooltip(Tooltip.create(progress(entry)))
                    .build());
            if (entry.wing() == selected) {
                b.active = false;
                wingEnd = wing(entry, right, top, colWidth);
            }
            y += 24;
        }
        bottom = Math.max(y, wingEnd);
    }

    /** "Restored", "In ruins" or "Stage 2 of 3". */
    static Component progress(CastleStatePayload.WingEntry entry) {
        if (!entry.wing().open()) {
            return Component.translatable("bobquest.screen.steward.later");
        }
        return entry.restored() ? Component.translatable("bobquest.screen.steward.restored")
                : Component.translatable("bobquest.screen.steward.stage", entry.stage() + 1, entry.wing().stages().size());
    }

    /** Lays out the picked wing's column; returns where it ends. */
    private int wing(CastleStatePayload.WingEntry entry, int x, int y, int colWidth) {
        CastleWing wing = entry.wing();
        texts.add(new Text(x, y, Component.empty().append(wing.displayName()).append(": ").append(progress(entry)), SkillsScreen.GOLD));
        y = wrapped(x, y + 13, colWidth, Component.translatable("bobquest.castle.about." + wing.id()), SkillsScreen.GRAY) + 4;
        if (!wing.open()) {
            return y;
        }
        if (entry.restored()) {
            y = wrapped(x, y, colWidth, Component.translatable("bobquest.castle.unlock." + wing.id()), GREEN) + 6;
            for (CastleStatePayload.DecorEntry decor : state.decor()) {
                if (decor.slot().wing() == wing) {
                    y = furniture(decor, x, y, colWidth);
                }
            }
            return y;
        }
        CastleWing.Stage stage = wing.stages().get(entry.stage());
        texts.add(new Text(x, y, Component.translatable("bobquest.castle.stage." + wing.id() + "." + stage.key()), SkillsScreen.WHITE));
        y += 13;
        for (CastleStatePayload.GoalEntry goal : entry.goals()) {
            icons.add(new Icon(x, y, goal.iconStack()));
            texts.add(new Text(x + 20, y + 4, CastleGoal.name(goal.key()), SkillsScreen.WHITE));
            Component count = count(goal);
            texts.add(new Text(x + colWidth - font.width(count), y + 4, count, goal.have() >= goal.need() ? GREEN : SkillsScreen.GRAY));
            y += ROW;
        }
        if (locked(state, wing)) {
            return wrapped(x, y + 4, colWidth, Component.translatable("bobquest.screen.steward.locked"), DIM_TEXT);
        }
        addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.charter.deliver"),
                        b -> PacketDistributor.sendToServer(new CastleActionPayload(Action.DELIVER, wing.ordinal(), 0)))
                .bounds(x, y + 4, colWidth, 20)
                .tooltip(Tooltip.create(Component.translatable("bobquest.screen.steward.deliver_tip")))
                .build());
        return wrapped(x, y + 30, colWidth, Component.translatable("bobquest.screen.steward.note"), DIM_TEXT);
    }

    /** Whether a wing must wait until the gatehouse's first stage, clearing the grounds, is done. */
    static boolean locked(CastleStatePayload state, CastleWing wing) {
        return wing != CastleWing.GATEHOUSE && state.wings().stream()
                .anyMatch(e -> e.wing() == CastleWing.GATEHOUSE && e.stage() < CastleWing.CLEARED);
    }

    /** A goal's progress, coins written as coins. */
    static Component count(CastleStatePayload.GoalEntry goal) {
        return Component.literal(goal.type() == CastleGoal.Type.COINS
                ? CharterScreen.copper(goal.have()) + " / " + CharterScreen.copper(goal.need())
                : goal.have() + " / " + goal.need());
    }

    /** One furniture slot: a row of option buttons, the one in place greyed out. */
    private int furniture(CastleStatePayload.DecorEntry decor, int x, int y, int colWidth) {
        CastleDecor slot = decor.slot();
        texts.add(new Text(x, y, Component.translatable("bobquest.castle.decor." + slot.id()), SkillsScreen.WHITE));
        y += 12;
        int size = 24;
        int bx = x;
        for (int i = 0; i < slot.options().size(); i++) {
            CastleDecor.Option option = slot.option(i);
            int index = i;
            if (bx + size > x + colWidth) {
                bx = x;
                y += size + 2;
            }
            Component name = option.block().getName();
            Component tip = i == decor.chosen() ? Component.translatable("bobquest.screen.steward.in_place", name)
                    : decor.owned().get(i) ? Component.translatable("bobquest.screen.steward.switch", name)
                    : Component.translatable("bobquest.screen.steward.buy", name, CharterScreen.copper(option.cost()));
            Button b = addRenderableWidget(Button.builder(Component.empty(),
                            p -> PacketDistributor.sendToServer(new CastleActionPayload(Action.FURNISH, slot.ordinal(), index)))
                    .bounds(bx, y, size, size)
                    .tooltip(Tooltip.create(tip))
                    .build());
            b.active = i != decor.chosen();
            icons.add(new Icon(bx + 4, y + 4, new ItemStack(option.block())));
            bx += size + 2;
        }
        return y + size + 8;
    }

    private int wrapped(int x, int y, int colWidth, Component text, int color) {
        for (FormattedCharSequence line : font.split(text, colWidth)) {
            texts.add(new Text(x, y, line, color));
            y += 10;
        }
        return y;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        int panelTop = top - 36;
        graphics.fill(left - 8, panelTop, left + panelWidth + 8, bottom + 6, SkillsScreen.PANEL);
        graphics.renderOutline(left - 8, panelTop, panelWidth + 16, bottom + 6 - panelTop, SkillsScreen.BORDER);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, top - 28, SkillsScreen.GOLD);
        graphics.drawCenteredString(font, Component.translatable("bobquest.screen.steward.found_by", state.foundBy()), width / 2, top - 16, SkillsScreen.GRAY);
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
