package dev.bobquest.client;

import dev.bobquest.perk.PerkSlot;
import dev.bobquest.perk.Perks;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillCurve;
import dev.bobquest.skill.SkillData;
import dev.bobquest.skill.SkillService;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * All 14 skills in four columns (combat, gathering, crafting, magic): level, progress to the next
 * level and perks taken. Click a skill to open its perk tree. Reads the player's synced skill
 * data every frame, so it stays current while open.
 */
public class SkillsScreen extends BobquestScreen {
    static final int PANEL = 0xC0101010;
    static final int PANEL_HOVER = 0xE0283040;
    static final int BORDER = 0xFF505860;
    static final int BAR_BACK = 0xFF202020;
    static final int BAR_FILL = 0xFF40A0E0;
    static final int GOLD = 0xFFFFC040;
    static final int GRAY = 0xFFA0A0A0;
    static final int WHITE = 0xFFFFFFFF;

    private static final String[] COLUMNS = {"combat", "gathering", "crafting", "magic"};
    private static final int CARD_HEIGHT = 34;
    private static final int GAP = 6;
    /** Narrower than the gap between rows, so four columns fit a 320 wide screen. */
    private static final int COLUMN_GAP = 4;
    /** Room for the level, to the right of the progress bar. */
    private static final int LEVEL_WIDTH = 16;

    private int cardWidth;
    private int left;
    private int top;
    private final SpotButton[] cards = new SpotButton[Skill.values().length];
    /** The skill to start on when not using a mouse, or null for the first. */
    private final Skill start;

    public SkillsScreen() {
        this(null);
    }

    SkillsScreen(Skill start) {
        super(Component.translatable("bobquest.screen.skills"));
        this.start = start;
    }

    @Override
    protected void init() {
        cardWidth = Math.min(130, (width - 20 - 3 * COLUMN_GAP) / 4);
        left = (width - (4 * cardWidth + 3 * COLUMN_GAP)) / 2;
        top = Math.max(44, (height - (4 * (CARD_HEIGHT + GAP) + 50)) / 2 + 40);
        for (Skill skill : Skill.values()) {
            int i = skill.ordinal();
            cards[i] = addRenderableWidget(new SpotButton(cardX(i), cardY(i), cardWidth, CARD_HEIGHT, skill.displayName(),
                    () -> minecraft.setScreen(new PerkTreeScreen(skill))));
        }
    }

    @Override
    protected void setInitialFocus() {
        super.setInitialFocus();
        if (start != null && getFocused() != null) {
            setInitialFocus(cards[start.ordinal()]);
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        int hintY = top + 4 * (CARD_HEIGHT + GAP) + 4;
        backing(graphics, left - 8, top - 42, left + 4 * cardWidth + 3 * COLUMN_GAP + 8, hintY + 15);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        SkillData data = SkillService.data(minecraft.player);
        graphics.drawCenteredString(font, title, width / 2, top - 36, WHITE);
        int unspent = data.perkPointsUnspent();
        Component summary = Component.translatable("bobquest.screen.summary", data.totalLevel(), unspent);
        graphics.drawCenteredString(font, summary, width / 2, top - 24, unspent > 0 ? GOLD : GRAY);

        for (int column = 0; column < COLUMNS.length; column++) {
            graphics.drawCenteredString(font, Component.translatable("bobquest.screen.group." + COLUMNS[column]),
                    left + column * (cardWidth + COLUMN_GAP) + cardWidth / 2, top - 11, GRAY);
        }
        Skill[] skills = Skill.values();
        for (int i = 0; i < skills.length; i++) {
            int x = cardX(i);
            int y = cardY(i);
            drawCard(graphics, skills[i], data, x, y, lit(cards[i]));
        }
        graphics.drawCenteredString(font, Component.translatable("bobquest.screen.skills_hint"), width / 2,
                top + 4 * (CARD_HEIGHT + GAP) + 4, GRAY);
    }

    private void drawCard(GuiGraphics graphics, Skill skill, SkillData data, int x, int y, boolean hover) {
        graphics.fill(x, y, x + cardWidth, y + CARD_HEIGHT, hover ? PANEL_HOVER : PANEL);
        graphics.renderOutline(x, y, cardWidth, CARD_HEIGHT, hover ? WHITE : BORDER);
        int level = data.level(skill);
        graphics.drawString(font, skill.displayName(), x + 5, y + 5, WHITE);
        String levelText = String.valueOf(level);
        graphics.drawString(font, levelText, x + cardWidth - 5 - font.width(levelText), y + 15, level >= SkillCurve.MAX_LEVEL ? GOLD : WHITE);

        int barX = x + 5;
        int barY = y + 17;
        int barWidth = cardWidth - 10 - LEVEL_WIDTH;
        graphics.fill(barX, barY, barX + barWidth, barY + 4, BAR_BACK);
        graphics.fill(barX, barY, barX + Math.round(barWidth * progress(data, skill)), barY + 4, level >= SkillCurve.MAX_LEVEL ? GOLD : BAR_FILL);

        int taken = 0;
        boolean canTake = false;
        for (PerkSlot slot : PerkSlot.values()) {
            var perk = Perks.get(skill, slot);
            if (data.hasPerk(perk.id())) {
                taken++;
            } else if (data.canUnlock(perk) == SkillData.UnlockResult.OK) {
                canTake = true;
            }
        }
        Component perks = Component.translatable("bobquest.screen.perks_taken", taken, PerkSlot.values().length);
        graphics.drawString(font, perks, x + 5, y + 24, canTake ? GOLD : GRAY);
    }

    /** How far through the current level, 0 to 1 (1 at max level). */
    static float progress(SkillData data, Skill skill) {
        int level = data.level(skill);
        if (level >= SkillCurve.MAX_LEVEL) {
            return 1;
        }
        return (float) SkillCurve.xpIntoLevel(data.xp(skill)) / SkillCurve.costOfNextLevel(level);
    }

    private int cardX(int index) {
        return left + (index / 4) * (cardWidth + COLUMN_GAP);
    }

    private int cardY(int index) {
        return top + (index % 4) * (CARD_HEIGHT + GAP);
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
