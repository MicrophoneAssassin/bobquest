package dev.bobquest.client;

import java.util.ArrayList;
import java.util.List;

import dev.bobquest.network.CharterActionPayload;
import dev.bobquest.network.CharterActionPayload.Action;
import dev.bobquest.network.CharterStatePayload;
import dev.bobquest.town.Town;
import dev.bobquest.town.TownLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The town charter screen. Left: the next level's project (what's in, what's missing) with a
 * Deliver button. Right: the town chest, waypoint travel, and for the founder the name box and
 * nicknames. Rebuilds itself when the server sends a fresh state, keeping what was typed.
 */
public class CharterScreen extends Screen {
    private static final int ROW = 18;
    private static final int GREEN = 0xFF7FD67F;

    private record Text(int x, int y, FormattedCharSequence text, int color) {
        Text(int x, int y, Component text, int color) {
            this(x, y, text.getVisualOrderText(), color);
        }
    }

    private record Icon(int x, int y, CharterStatePayload.Need need) {
    }

    private CharterStatePayload state;
    private final List<Text> texts = new ArrayList<>();
    private final List<Icon> icons = new ArrayList<>();
    private boolean naming;
    private EditBox nameBox;
    private EditBox nickPlayerBox;
    private EditBox nickBox;
    private String keptName;
    private String keptNickPlayer = "";
    private String keptNick = "";
    private int left;
    private int right;
    private int colWidth;
    private int top;

    public CharterScreen(boolean naming) {
        super(Component.translatable("bobquest.screen.charter"));
        this.naming = naming;
    }

    /** Called when a state arrives: opens the screen, or refreshes it if it's showing this charter. */
    public static void received(CharterStatePayload state, CharterStatePayload before) {
        Minecraft minecraft = Minecraft.getInstance();
        if (state.open() != CharterStatePayload.REFRESH) {
            minecraft.setScreen(new CharterScreen(state.open() == CharterStatePayload.OPEN_NAMING));
        } else if (minecraft.screen instanceof CharterScreen screen && before != null && before.pos().equals(state.pos())) {
            screen.keep();
            screen.rebuildWidgets();
        }
    }

    private void keep() {
        if (nameBox != null) {
            keptName = nameBox.getValue();
        }
        if (nickPlayerBox != null) {
            keptNickPlayer = nickPlayerBox.getValue();
            keptNick = nickBox.getValue();
        }
    }

    @Override
    protected void init() {
        state = CharterStatePayload.latest;
        if (state == null) {
            onClose();
            return;
        }
        texts.clear();
        icons.clear();
        int total = Math.min(width - 20, 440);
        colWidth = total / 2 - 8;
        left = (width - total) / 2;
        right = left + colWidth + 16;
        top = Math.max(46, height / 2 - 100);

        // ---- Left: the project ----
        int y = top;
        TownLevel next = state.maxed() ? null : TownLevel.of(state.level() + 1);
        if (next == null) {
            texts.add(new Text(left, y, Component.translatable("bobquest.screen.charter.top"), SkillsScreen.GOLD));
            y += 12;
        } else {
            texts.add(new Text(left, y, Component.translatable("bobquest.screen.charter.project", next.number()), SkillsScreen.GOLD));
            y += 12;
            y = wrapped(left, y, Component.translatable("bobquest.screen.charter.unlocks",
                    Component.translatable("bobquest.town.unlock." + next.number()), next.radius()), SkillsScreen.GRAY) + 4;
            for (CharterStatePayload.Need need : state.needs()) {
                icons.add(new Icon(left, y, need));
                Component line = Component.translatable("bobquest.town.need." + need.key());
                texts.add(new Text(left + 20, y + 4, line, SkillsScreen.WHITE));
                Component count = Component.literal(need.have() + " / " + need.need());
                texts.add(new Text(left + colWidth - font.width(count), y + 4, count, need.have() >= need.need() ? GREEN : SkillsScreen.GRAY));
                y += ROW;
            }
            Component coins = Component.translatable("bobquest.screen.charter.coins");
            texts.add(new Text(left + 20, y + 4, coins, SkillsScreen.WHITE));
            Component count = Component.literal(copper(state.coinsHave()) + " / " + copper(state.coinsNeed()));
            texts.add(new Text(left + colWidth - font.width(count), y + 4, count, state.coinsHave() >= state.coinsNeed() ? GREEN : SkillsScreen.GRAY));
            y += ROW + 4;
            addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.charter.deliver"), b -> send(Action.DELIVER))
                    .bounds(left, y, colWidth, 20)
                    .tooltip(Tooltip.create(Component.translatable("bobquest.screen.charter.deliver_tip")))
                    .build());
            y += 28;
        }
        texts.add(new Text(left, y, Component.translatable("bobquest.screen.charter.protection"), SkillsScreen.GRAY));

        // ---- Right: chest, travel, name, nicknames ----
        y = top;
        Button chest = addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.charter.chest"), b -> send(Action.CHEST))
                .bounds(right, y, colWidth, 20).build());
        if (state.level() < TownLevel.CHEST) {
            chest.active = false;
            chest.setTooltip(Tooltip.create(Component.translatable("bobquest.screen.charter.needs_level", TownLevel.CHEST)));
        }
        y += 26;

        texts.add(new Text(right, y, Component.translatable("bobquest.screen.charter.travel"), SkillsScreen.GRAY));
        y += 12;
        if (state.level() < TownLevel.WAYPOINT) {
            y = wrapped(right, y, Component.translatable("bobquest.screen.charter.needs_level", TownLevel.WAYPOINT), 0xFF707070) + 4;
        } else if (state.waypoints().isEmpty()) {
            y = wrapped(right, y, Component.translatable("bobquest.screen.charter.no_waypoints"), 0xFF707070) + 4;
        } else {
            int shown = 0;
            for (CharterStatePayload.Waypoint w : state.waypoints()) {
                if (shown++ >= 4) {
                    break;
                }
                String where = font.plainSubstrByWidth(w.name(), colWidth - 60);
                texts.add(new Text(right, y + 3, Component.literal(where), SkillsScreen.WHITE));
                addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.charter.go"),
                                b -> PacketDistributor.sendToServer(new CharterActionPayload(state.pos(), Action.TRAVEL, "", "", w.id())))
                        .bounds(right + colWidth - 50, y, 50, 14)
                        .tooltip(Tooltip.create(Component.literal(dimension(w.dimension()) + "  " + w.x() + ", " + w.z())))
                        .build());
                y += 16;
            }
        }
        y += 6;

        if (state.manage()) {
            texts.add(new Text(right, y, Component.translatable("bobquest.screen.charter.name"), SkillsScreen.GRAY));
            y += 11;
            nameBox = new EditBox(font, right, y, colWidth - 56, 16, Component.translatable("bobquest.screen.charter.name"));
            nameBox.setMaxLength(Town.MAX_NAME);
            nameBox.setValue(keptName != null ? keptName : state.name());
            addRenderableWidget(nameBox);
            addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.charter.rename"),
                            b -> PacketDistributor.sendToServer(new CharterActionPayload(state.pos(), Action.RENAME, nameBox.getValue(), "", 0)))
                    .bounds(right + colWidth - 52, y, 52, 16).build());
            if (naming) {
                setInitialFocus(nameBox);
                nameBox.moveCursorToEnd(false);
                nameBox.setHighlightPos(0);
                naming = false;
            }
            y += 22;
        } else {
            nameBox = null;
        }

        texts.add(new Text(right, y, Component.translatable("bobquest.screen.charter.nicknames"), SkillsScreen.GRAY));
        y += 11;
        if (state.manage()) {
            int half = (colWidth - 40) / 2;
            nickPlayerBox = new EditBox(font, right, y, half, 16, Component.translatable("bobquest.screen.charter.player"));
            nickPlayerBox.setHint(Component.translatable("bobquest.screen.charter.player"));
            nickPlayerBox.setMaxLength(16);
            nickPlayerBox.setValue(keptNickPlayer);
            nickBox = new EditBox(font, right + half + 4, y, half, 16, Component.translatable("bobquest.screen.charter.nickname"));
            nickBox.setHint(Component.translatable("bobquest.screen.charter.nickname"));
            nickBox.setMaxLength(Town.MAX_NICKNAME);
            nickBox.setValue(keptNick);
            addRenderableWidget(nickPlayerBox);
            addRenderableWidget(nickBox);
            addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.charter.set"), b -> {
                        PacketDistributor.sendToServer(new CharterActionPayload(state.pos(), Action.NICK, nickPlayerBox.getValue(), nickBox.getValue(), 0));
                        keptNickPlayer = "";
                        keptNick = "";
                        nickPlayerBox.setValue("");
                        nickBox.setValue("");
                    })
                    .bounds(right + colWidth - 32, y, 32, 16).build());
            y += 20;
        } else {
            nickPlayerBox = null;
            nickBox = null;
        }
        if (state.nicknames().isEmpty()) {
            wrapped(right, y + 2, Component.translatable(state.manage() ? "bobquest.screen.charter.no_nicknames_founder"
                    : "bobquest.screen.charter.no_nicknames", state.founder()), 0xFF707070);
        }
        int shown = 0;
        for (CharterStatePayload.Nick nick : state.nicknames()) {
            if (shown++ >= 5) {
                texts.add(new Text(right, y + 3, Component.translatable("bobquest.screen.party.more", state.nicknames().size() - 5), 0xFF707070));
                break;
            }
            texts.add(new Text(right, y + 3, Component.literal(font.plainSubstrByWidth(nick.name(), colWidth / 2 - 4)), SkillsScreen.WHITE));
            texts.add(new Text(right + colWidth / 2, y + 3, Component.literal(font.plainSubstrByWidth(nick.nickname(), colWidth / 2 - 22)), SkillsScreen.GOLD));
            if (state.manage()) {
                addRenderableWidget(Button.builder(Component.literal("✕"),
                                b -> PacketDistributor.sendToServer(new CharterActionPayload(state.pos(), Action.NICK, nick.name(), "", 0)))
                        .bounds(right + colWidth - 16, y, 16, 14)
                        .tooltip(Tooltip.create(Component.translatable("bobquest.screen.charter.remove_nickname", nick.name())))
                        .build());
            }
            y += 16;
        }
    }

    private int wrapped(int x, int y, Component text, int color) {
        for (FormattedCharSequence line : font.split(text, colWidth)) {
            texts.add(new Text(x, y, line, color));
            y += 10;
        }
        return y;
    }

    /** Copper as gold, silver and copper coins, e.g. "2g 6s 3c". */
    static String copper(int amount) {
        int gold = amount / 81;
        int silver = amount % 81 / 9;
        int copper = amount % 9;
        StringBuilder s = new StringBuilder();
        if (gold > 0) {
            s.append(gold).append("g ");
        }
        if (silver > 0) {
            s.append(silver).append("s ");
        }
        if (copper > 0 || s.isEmpty()) {
            s.append(copper).append("c");
        }
        return s.toString().trim();
    }

    private static String dimension(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? id : rl.getPath().replace('_', ' ');
    }

    private void send(Action action) {
        PacketDistributor.sendToServer(CharterActionPayload.of(state.pos(), action));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, Component.literal(state.name()), width / 2, top - 38, SkillsScreen.GOLD);
        Component sub = Component.translatable("bobquest.screen.charter.level", state.level(), TownLevel.max(), state.radius());
        graphics.drawCenteredString(font, sub, width / 2, top - 26, SkillsScreen.WHITE);
        Component origin = state.claimed().isEmpty()
                ? Component.translatable("bobquest.screen.charter.founded_by", state.founder())
                : Component.translatable("bobquest.screen.charter.claimed_by", state.founder());
        graphics.drawCenteredString(font, origin, width / 2, top - 15, SkillsScreen.GRAY);
        for (Icon icon : icons) {
            graphics.renderItem(icon.need().iconStack(), icon.x(), icon.y());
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
