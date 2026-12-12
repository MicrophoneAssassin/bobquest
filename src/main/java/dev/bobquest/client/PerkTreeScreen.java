package dev.bobquest.client;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import dev.bobquest.network.UnlockPerkPayload;
import dev.bobquest.perk.Perk;
import dev.bobquest.perk.PerkSlot;
import dev.bobquest.perk.Perks;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillCurve;
import dev.bobquest.skill.SkillData;
import dev.bobquest.skill.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.tooltip.BelowOrAboveWidgetTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * One skill's 9-perk tree, laid out as the simplified web (root at the bottom, capstone at the
 * top). Hover a perk (or move to it) for what it does and what it needs; click a perk you can take, then click
 * it again to spend the point.
 */
public class PerkTreeScreen extends BobquestScreen {
    private static final int UNLOCKED_FILL = 0xD0204a20;
    private static final int UNLOCKED_BORDER = 0xFF60D060;
    private static final int ARMED_FILL = 0xD0605010;
    private static final int LOCKED_TEXT = 0xFF808080;
    private static final int LINE_ON = 0xFF60D060;
    private static final int LINE_OFF = 0xFF505050;
    private static final int NODE_HEIGHT = 20;
    private static final int ROW_STEP = 32;
    /** How far above the tree the title, progress bar and points start. */
    private static final int HEADER = 52;

    private final Skill skill;
    private int nodeWidth;
    private int columnStep;
    private int treeTop;
    private String armed;
    private final Map<PerkSlot, SpotButton> nodes = new EnumMap<>(PerkSlot.class);

    public PerkTreeScreen(Skill skill) {
        super(skill.displayName());
        this.skill = skill;
    }

    @Override
    protected void init() {
        nodeWidth = Math.max(70, Math.min(116, (width - 20) / 3 - 10));
        columnStep = (nodeWidth + 12) / 2;
        treeTop = Math.max(64, (height - (4 * ROW_STEP + NODE_HEIGHT)) / 2 + 20);
        // Before the Back button, so keys and controllers start at the root.
        for (PerkSlot slot : PerkSlot.values()) {
            nodes.put(slot, addRenderableWidget(new SpotButton(nodeX(slot), nodeY(slot), nodeWidth, NODE_HEIGHT,
                    Perks.get(skill, slot).displayName(), () -> press(slot))));
        }
        addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.back"),
                b -> minecraft.setScreen(new SkillsScreen(skill))).bounds(nodeX(PerkSlot.A2), treeTop - HEADER - 2, 50, 20).build());
    }

    // Where each slot sits: column from -2 (far left) to 2 (far right), row from 0 (bottom) to 4 (top).
    private static int column(PerkSlot slot) {
        return switch (slot) {
            case ROOT, MID, CAP -> 0;
            case A1, A3 -> -1;
            case B1, B3 -> 1;
            case A2 -> -2;
            case B2 -> 2;
        };
    }

    private int nodeX(PerkSlot slot) {
        return width / 2 + column(slot) * columnStep - nodeWidth / 2;
    }

    private int nodeY(PerkSlot slot) {
        return treeTop + (4 - slot.row()) * ROW_STEP;
    }

    /** The perk to explain: the one under the mouse, or else the one keys or a controller are on. */
    private PerkSlot current() {
        PerkSlot chosen = null;
        for (PerkSlot slot : PerkSlot.values()) {
            if (nodes.get(slot).isHovered()) {
                return slot;
            }
            if (chosen(nodes.get(slot))) {
                chosen = slot;
            }
        }
        return chosen;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        backing(graphics, nodeX(PerkSlot.A2) - 8, treeTop - HEADER - 8, nodeX(PerkSlot.B2) + nodeWidth + 8,
                nodeY(PerkSlot.ROOT) + NODE_HEIGHT + 8);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        SkillData data = SkillService.data(minecraft.player);
        drawHeader(graphics, data);

        for (PerkSlot slot : PerkSlot.values()) {
            for (PerkSlot parent : slot.parents()) {
                boolean on = data.hasPerk(Perks.get(skill, slot).id()) && data.hasPerk(Perks.get(skill, parent).id());
                drawLine(graphics, nodeX(parent) + nodeWidth / 2, nodeY(parent), nodeX(slot) + nodeWidth / 2,
                        nodeY(slot) + NODE_HEIGHT, on ? LINE_ON : LINE_OFF);
            }
        }
        int sideY = nodeY(PerkSlot.CAP) + 6;
        String key = "perk_side.bobquest." + skill.id();
        graphics.drawCenteredString(font, Component.translatable(key + ".a"), width / 2 - 2 * columnStep, sideY, SkillsScreen.GRAY);
        graphics.drawCenteredString(font, Component.translatable(key + ".b"), width / 2 + 2 * columnStep, sideY, SkillsScreen.GRAY);

        PerkSlot current = current();
        for (PerkSlot slot : PerkSlot.values()) {
            drawNode(graphics, Perks.get(skill, slot), data, slot == current);
        }
        if (current != null) {
            SpotButton node = nodes.get(current);
            graphics.renderTooltip(font, tooltip(Perks.get(skill, current), data), node.isHovered()
                    ? DefaultTooltipPositioner.INSTANCE : new BelowOrAboveWidgetTooltipPositioner(node.getRectangle()), mouseX, mouseY);
        }
    }

    private void drawHeader(GuiGraphics graphics, SkillData data) {
        int y = treeTop - HEADER;
        int level = data.level(skill);
        Component heading = Component.translatable("bobquest.screen.tree_title", skill.displayName(), level);
        graphics.drawCenteredString(font, heading, width / 2, y, SkillsScreen.WHITE);
        int barWidth = 160;
        int barX = width / 2 - barWidth / 2;
        graphics.fill(barX, y + 13, barX + barWidth, y + 17, SkillsScreen.BAR_BACK);
        graphics.fill(barX, y + 13, barX + Math.round(barWidth * SkillsScreen.progress(data, skill)), y + 17,
                level >= SkillCurve.MAX_LEVEL ? SkillsScreen.GOLD : SkillsScreen.BAR_FILL);
        Component progress = level >= SkillCurve.MAX_LEVEL
                ? Component.translatable("bobquest.screen.mastered")
                : Component.translatable("bobquest.screen.progress", SkillCurve.xpIntoLevel(data.xp(skill)), SkillCurve.costOfNextLevel(level));
        graphics.drawCenteredString(font, progress, width / 2, y + 21, SkillsScreen.GRAY);
        int unspent = data.perkPointsUnspent();
        graphics.drawCenteredString(font, Component.translatable("bobquest.screen.points", unspent), width / 2, y + 33,
                unspent > 0 ? SkillsScreen.GOLD : SkillsScreen.GRAY);
    }

    private void drawNode(GuiGraphics graphics, Perk perk, SkillData data, boolean hovered) {
        int x = nodeX(perk.slot());
        int y = nodeY(perk.slot());
        boolean unlocked = data.hasPerk(perk.id());
        boolean available = !unlocked && data.canUnlock(perk) == SkillData.UnlockResult.OK;
        boolean isArmed = perk.id().equals(armed) && available;
        int fill = unlocked ? UNLOCKED_FILL : isArmed ? ARMED_FILL : hovered ? SkillsScreen.PANEL_HOVER : SkillsScreen.PANEL;
        int border = hovered ? SkillsScreen.WHITE : unlocked ? UNLOCKED_BORDER : available ? SkillsScreen.GOLD : SkillsScreen.BORDER;
        int text = unlocked || available ? SkillsScreen.WHITE : LOCKED_TEXT;
        graphics.fill(x, y, x + nodeWidth, y + NODE_HEIGHT, fill);
        graphics.renderOutline(x, y, nodeWidth, NODE_HEIGHT, border);
        FormattedText name = font.substrByWidth(perk.displayName(), nodeWidth - 6);
        graphics.drawCenteredString(font, net.minecraft.locale.Language.getInstance().getVisualOrder(name),
                x + nodeWidth / 2, y + 6, text);
    }

    private List<FormattedCharSequence> tooltip(Perk perk, SkillData data) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(perk.displayName().copy().withStyle(ChatFormatting.GOLD).getVisualOrderText());
        lines.addAll(font.split(perk.description().copy().withStyle(ChatFormatting.GRAY), 200));
        Component requires = perk.slot() == PerkSlot.ROOT
                ? Component.translatable("bobquest.screen.requires_root")
                : Component.translatable("bobquest.screen.requires", perk.slot().requiredLevel());
        lines.add(requires.copy().withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        Component status;
        if (data.hasPerk(perk.id())) {
            status = Component.translatable("bobquest.screen.status.unlocked").withStyle(ChatFormatting.GREEN);
        } else {
            SkillData.UnlockResult result = data.canUnlock(perk);
            status = switch (result) {
                case OK -> perk.id().equals(armed)
                        ? Component.translatable("bobquest.screen.status.confirm").withStyle(ChatFormatting.YELLOW)
                        : Component.translatable("bobquest.screen.status.ok").withStyle(ChatFormatting.YELLOW);
                case LEVEL_TOO_LOW -> Component.translatable("bobquest.screen.status.level_too_low", skill.displayName(),
                        perk.slot().requiredLevel()).withStyle(ChatFormatting.RED);
                case NOT_CONNECTED -> Component.translatable("bobquest.screen.status.not_connected").withStyle(ChatFormatting.RED);
                case NO_POINTS -> Component.translatable("bobquest.screen.status.no_points").withStyle(ChatFormatting.RED);
                default -> Component.empty();
            };
        }
        lines.addAll(font.split(status, 200));
        if (!perk.active()) {
            lines.add(Component.translatable("bobquest.screen.status.inactive").withStyle(ChatFormatting.DARK_RED).getVisualOrderText());
        }
        return lines;
    }

    /** A 1-pixel line from one point to another. */
    private static void drawLine(GuiGraphics graphics, int x1, int y1, int x2, int y2, int color) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        for (int i = 0; i <= steps; i++) {
            int x = x1 + Math.round((x2 - x1) * (float) i / Math.max(1, steps));
            int y = y1 + Math.round((y2 - y1) * (float) i / Math.max(1, steps));
            graphics.fill(x, y, x + 1, y + 1, color);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        armed = null;
        return false;
    }

    /** The first press on a perk you can take marks it, the second spends the point. */
    private void press(PerkSlot slot) {
        Perk perk = Perks.get(skill, slot);
        SkillData data = SkillService.data(minecraft.player);
        if (data.canUnlock(perk) != SkillData.UnlockResult.OK) {
            armed = null;
            return;
        }
        if (perk.id().equals(armed)) {
            PacketDistributor.sendToServer(new UnlockPerkPayload(perk.id()));
            armed = null;
        } else {
            armed = perk.id();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (SkillKeys.OPEN_SKILLS.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
