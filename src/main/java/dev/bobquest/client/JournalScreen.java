package dev.bobquest.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.lwjgl.glfw.GLFW;

import dev.bobquest.castle.CastleGoal;
import dev.bobquest.discovery.Place;
import dev.bobquest.journal.TravelPoint;
import dev.bobquest.journal.Waystones;
import dev.bobquest.network.JournalActionPayload;
import dev.bobquest.network.CastleStatePayload;
import dev.bobquest.network.JournalStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The journal (J). Tabs: Places (what you've discovered), Towns (every claimed town), Castle (its wings and goals) and Travel
 * (the travel points you know). Each row shows how far away it is and which way. Opened at a
 * waystone or a level 3 charter, the Travel tab has a Go button per point, and the owner of the
 * waystone can rename it. Rebuilds itself whenever the server sends a new journal.
 */
public class JournalScreen extends BobquestScreen {
    public enum Tab {
        PLACES, TOWNS, CASTLE, TRAVEL
    }

    private static final int ROW = 16;
    /** Room kept above the panel for the title and tabs, and below it for the scroll line. */
    private static final int HEADER = 42;
    private static final int FOOTER = 15;
    private static final int DIM_TEXT = 0xFF707070;
    /** The tab last looked at, kept between openings. */
    private static Tab lastTab = Tab.PLACES;

    private record Text(int x, int y, FormattedCharSequence text, int color) {
        Text(int x, int y, Component text, int color) {
            this(x, y, text.getVisualOrderText(), color);
        }
    }

    /** One line of a tab: what it is, where, and (travel tab) its key. */
    private record Row(Component name, ResourceLocation dimension, int x, int z, String key, int color) {
    }

    private JournalStatePayload state;
    private Tab tab;
    private final List<Text> texts = new ArrayList<>();
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;
    private int scroll;
    /** How far the scroll buttons and Page Up/Down move. */
    private int page = 1;
    private EditBox renameBox;
    /** The nearest point that can be travelled to, when standing by one. */
    private Button firstGo;
    private String keptRename;

    public JournalScreen(Tab tab) {
        super(Component.translatable("bobquest.screen.journal"));
        this.tab = tab;
    }

    /** Called on the client for every journal the server sends. */
    public static void received(JournalStatePayload state) {
        Minecraft minecraft = Minecraft.getInstance();
        if (state.open() == JournalStatePayload.OPEN) {
            minecraft.setScreen(new JournalScreen(state.from().isEmpty() ? lastTab : Tab.TRAVEL));
        } else if (minecraft.screen instanceof JournalScreen screen) {
            screen.keep();
            screen.rebuildWidgets();
        }
        if (ModList.get().isLoaded("journeymap")) {
            dev.bobquest.journal.compat.JourneyMapMarkers.refresh(state);
        }
    }

    /** The castle's state changed while the journal is open. */
    void castleChanged() {
        if (tab == Tab.CASTLE) {
            rebuildWidgets();
        }
    }

    private void keep() {
        if (renameBox != null) {
            keptRename = renameBox.getValue();
        }
    }

    @Override
    protected void init() {
        state = JournalStatePayload.latest;
        lastTab = tab;
        texts.clear();
        renameBox = null;
        firstGo = null;
        panelWidth = Math.min(width - 20, 340);
        panelHeight = Math.min(height - HEADER - FOOTER, 230);
        left = (width - panelWidth) / 2;
        top = Math.max(HEADER, (height - panelHeight) / 2 + 10);

        Tab[] tabs = Tab.values();
        int tabWidth = (panelWidth - 4 * (tabs.length - 1)) / tabs.length;
        for (int i = 0; i < tabs.length; i++) {
            Tab t = tabs[i];
            Button b = addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.journal.tab." + t.name().toLowerCase()), x -> {
                        tab = t;
                        scroll = 0;
                        rebuildWidgets();
                    })
                    .bounds(left + i * (tabWidth + 4), top - 24, tabWidth, 18).build());
            b.active = t != tab;
        }

        int y = top + 6;
        if (tab == Tab.CASTLE) {
            castle(y);
            return;
        }
        List<Row> rows = rows();
        boolean traveling = tab == Tab.TRAVEL && !state.from().isEmpty();
        if (tab == Tab.TRAVEL) {
            Component note = state.from().isEmpty()
                    ? Component.translatable("bobquest.screen.journal.travel_away")
                    : Component.translatable("bobquest.screen.journal.travel_here", hereName());
            for (FormattedCharSequence line : font.split(note, panelWidth - 12)) {
                texts.add(new Text(left + 6, y, line, state.from().isEmpty() ? DIM_TEXT : SkillsScreen.GOLD));
                y += 10;
            }
            y += 4;
        }
        int bottom = top + panelHeight - (tab == Tab.TRAVEL && state.canRename() ? 28 : 6);
        int visible = Math.max(1, (bottom - y) / ROW);
        scroll = Mth.clamp(scroll, 0, Math.max(0, rows.size() - visible));
        if (rows.isEmpty()) {
            texts.add(new Text(left + 6, y + 4, Component.translatable("bobquest.screen.journal.empty." + tab.name().toLowerCase()), DIM_TEXT));
        }
        for (int i = scroll; i < Math.min(rows.size(), scroll + visible); i++) {
            Row row = rows.get(i);
            int nameWidth = panelWidth - 12 - 110 - (traveling ? 40 : 0);
            texts.add(new Text(left + 6, y + 4, Component.literal(font.plainSubstrByWidth(row.name().getString(), nameWidth)), row.color()));
            Component where = where(row);
            int whereRight = left + panelWidth - 6 - (traveling ? 40 : 0);
            texts.add(new Text(whereRight - font.width(where), y + 4, where, SkillsScreen.GRAY));
            if (traveling) {
                boolean here = row.key().equals(state.from());
                Button go = addRenderableWidget(Button.builder(Component.translatable(here ? "bobquest.screen.journal.here" : "bobquest.screen.journal.go"), b -> {
                            PacketDistributor.sendToServer(new JournalActionPayload(JournalActionPayload.Action.TRAVEL, row.key()));
                            onClose();
                        })
                        .bounds(left + panelWidth - 42, y, 36, 14).build());
                go.active = !here;
                if (!here && firstGo == null) {
                    firstGo = go;
                }
            }
            y += ROW;
        }
        if (rows.size() > visible) {
            page = visible;
            scrollButtons(rows.size() - visible);
            Component more = Component.translatable("bobquest.screen.journal.scroll", scroll + 1, Math.min(rows.size(), scroll + visible), rows.size());
            texts.add(new Text(left + panelWidth - 6 - font.width(more), top + panelHeight + 4, more, DIM_TEXT));
        }

        if (tab == Tab.TRAVEL && state.canRename()) {
            int ry = top + panelHeight - 22;
            renameBox = new EditBox(font, left + 6, ry, panelWidth - 76, 16, Component.translatable("bobquest.screen.journal.rename"));
            renameBox.setMaxLength(Waystones.MAX_NAME);
            renameBox.setValue(keptRename != null ? keptRename : hereName().getString());
            keptRename = null;
            addRenderableWidget(renameBox);
            addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.journal.rename"),
                            b -> PacketDistributor.sendToServer(new JournalActionPayload(JournalActionPayload.Action.RENAME, renameBox.getValue())))
                    .bounds(left + panelWidth - 66, ry, 60, 16)
                    .tooltip(Tooltip.create(Component.translatable("bobquest.screen.journal.rename_tip")))
                    .build());
        }
    }

    /** Keys and controllers start on the nearest Go button, which is what the Travel tab is for. */
    @Override
    protected void setInitialFocus() {
        super.setInitialFocus();
        if (firstGo != null && getFocused() != null) {
            setInitialFocus(firstGo);
        }
    }

    /** Up and down buttons under the panel, for scrolling without a wheel. */
    private void scrollButtons(int max) {
        int y = top + panelHeight + 2;
        addRenderableWidget(Button.builder(Component.literal("▲"), b -> scrollBy(-page))
                .bounds(left, y, 24, 12)
                .tooltip(Tooltip.create(Component.translatable("bobquest.screen.journal.up"))).build()).active = scroll > 0;
        addRenderableWidget(Button.builder(Component.literal("▼"), b -> scrollBy(page))
                .bounds(left + 28, y, 24, 12)
                .tooltip(Tooltip.create(Component.translatable("bobquest.screen.journal.down"))).build()).active = scroll < max;
    }

    private void scrollBy(int rows) {
        int before = scroll;
        // The rebuild keeps it from going past the end.
        scroll = Math.max(0, scroll + rows);
        if (scroll != before) {
            keep();
            rebuildWidgets();
        }
    }

    /** The castle tab: where it is and what each wing needs, or a nudge to go and find it. */
    private void castle(int y) {
        CastleStatePayload castle = CastleStatePayload.latest;
        int right = left + panelWidth - 6;
        if (!castle.found()) {
            Component note = Component.translatable(castle.exists() ? "bobquest.screen.journal.castle.unfound" : "bobquest.screen.journal.castle.none");
            for (FormattedCharSequence line : font.split(note, panelWidth - 12)) {
                texts.add(new Text(left + 6, y + 4, line, DIM_TEXT));
                y += 10;
            }
            return;
        }
        texts.add(new Text(left + 6, y, Component.translatable("bobquest.screen.steward.found_by", castle.foundBy()), SkillsScreen.GOLD));
        Component where = where(new Row(title, Level.OVERWORLD.location(), castle.pos().getX(), castle.pos().getZ(), "", 0));
        texts.add(new Text(right - font.width(where), y, where, SkillsScreen.GRAY));
        y += 16;
        // All the goals together are taller than the panel: scroll by whole wings.
        int bottom = top + panelHeight - 4;
        List<CastleStatePayload.WingEntry> wings = castle.wings();
        int last = wings.size();
        for (int space = bottom - y; last > 0 && space >= height(castle, wings.get(last - 1)); last--) {
            space -= height(castle, wings.get(last - 1));
        }
        scroll = Mth.clamp(scroll, 0, last);
        int shown = scroll;
        for (; shown < wings.size() && (shown == scroll || y + height(castle, wings.get(shown)) <= bottom); shown++) {
            CastleStatePayload.WingEntry wing = wings.get(shown);
            Component progress = StewardScreen.progress(wing);
            boolean locked = StewardScreen.locked(castle, wing.wing());
            texts.add(new Text(left + 6, y, wing.wing().displayName(), wing.wing().open() && !locked ? SkillsScreen.WHITE : DIM_TEXT));
            texts.add(new Text(right - font.width(progress), y, progress, wing.restored() ? 0xFF80E080 : DIM_TEXT));
            y += 13;
            if (locked) {
                continue;
            }
            for (CastleStatePayload.GoalEntry goal : wing.goals()) {
                Component count = StewardScreen.count(goal);
                texts.add(new Text(left + 18, y, CastleGoal.name(goal.key()), SkillsScreen.GRAY));
                texts.add(new Text(right - font.width(count), y, count, goal.have() >= goal.need() ? 0xFF80E080 : SkillsScreen.GRAY));
                y += 11;
            }
        }
        if (shown - scroll < wings.size()) {
            page = 1;
            scrollButtons(last);
            Component more = Component.translatable("bobquest.screen.journal.scroll", scroll + 1, shown, wings.size());
            texts.add(new Text(left + panelWidth - 6 - font.width(more), top + panelHeight + 4, more, DIM_TEXT));
        }
    }

    /** How tall a wing is in the castle tab. Wings that can't be worked on yet only show their name. */
    private static int height(CastleStatePayload castle, CastleStatePayload.WingEntry wing) {
        return 13 + (StewardScreen.locked(castle, wing.wing()) ? 0 : 11 * wing.goals().size());
    }

    private Component hereName() {
        for (JournalStatePayload.PointEntry p : state.points()) {
            if (p.key().equals(state.from())) {
                return Component.literal(p.name());
            }
        }
        return Component.literal("?");
    }

    /** The current tab's rows: same-dimension entries nearest first, then the rest. */
    private List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        switch (tab) {
            case PLACES -> state.places().forEach(p -> rows.add(new Row(
                    p.cleared() ? Component.translatable("bobquest.screen.journal.cleared", Place.name(p.structure())) : Place.name(p.structure()),
                    p.dimension(), p.x(), p.z(), "", p.cleared() ? 0xFF80E080 : SkillsScreen.WHITE)));
            case TOWNS -> state.towns().forEach(t -> rows.add(new Row(
                    Component.translatable("bobquest.screen.journal.town", t.name(), t.level()), t.dimension(), t.pos().getX(), t.pos().getZ(), "", SkillsScreen.WHITE)));
            case CASTLE -> {
            }
            case TRAVEL -> state.points().forEach(p -> rows.add(new Row(Component.literal(p.name()), p.dimension(), p.pos().getX(), p.pos().getZ(), p.key(),
                    p.kind() == TravelPoint.Kind.TOWN ? 0xFF80E080 : p.kind() == TravelPoint.Kind.TAVERN || p.kind() == TravelPoint.Kind.CASTLE ? SkillsScreen.GOLD : 0xFF80D0FF)));
        }
        ResourceLocation here = minecraft.player.level().dimension().location();
        rows.sort(Comparator.comparing((Row r) -> !r.dimension().equals(here)).thenComparingDouble(this::distance));
        return rows;
    }

    private double distance(Row row) {
        double dx = row.x() + 0.5 - minecraft.player.getX();
        double dz = row.z() + 0.5 - minecraft.player.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** "312 m NE" in this dimension, or the dimension's name elsewhere. */
    private Component where(Row row) {
        if (!row.dimension().equals(minecraft.player.level().dimension().location())) {
            return dimensionName(row.dimension());
        }
        int dist = (int) Math.round(distance(row));
        if (dist < 16) {
            return Component.translatable("bobquest.screen.journal.nearby");
        }
        double dx = row.x() + 0.5 - minecraft.player.getX();
        double dz = row.z() + 0.5 - minecraft.player.getZ();
        return Component.translatable("bobquest.screen.journal.away", dist, Component.translatable("bobquest.direction." + direction(dx, dz)));
    }

    /** The eight-way compass direction of a vector: north is negative z. */
    public static String direction(double dx, double dz) {
        double angle = Math.toDegrees(Math.atan2(dx, -dz));
        int sector = (int) Math.floorMod(Math.round(angle / 45.0), 8);
        return new String[] {"n", "ne", "e", "se", "s", "sw", "w", "nw"}[sector];
    }

    static Component dimensionName(ResourceLocation dim) {
        if (dim.equals(Level.OVERWORLD.location())) {
            return Component.translatable("bobquest.dimension.overworld");
        }
        if (dim.equals(Level.NETHER.location())) {
            return Component.translatable("bobquest.dimension.nether");
        }
        if (dim.equals(Level.END.location())) {
            return Component.translatable("bobquest.dimension.end");
        }
        return Component.literal(dim.getPath().replace('_', ' '));
    }

    @Override
    public void tick() {
        if (JournalStatePayload.latest != state) {
            keep();
            rebuildWidgets();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrollBy(-(int) Math.signum(scrollY));
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, top - 38, SkillsScreen.WHITE);
        for (Text text : texts) {
            graphics.drawString(font, text.text(), text.x(), text.y(), text.color());
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        // Round the title, tabs and scroll line too; the list gets its own frame inside.
        backing(graphics, left - 8, top - HEADER, left + panelWidth + 8, top + panelHeight + FOOTER + 2);
        graphics.renderOutline(left, top, panelWidth, panelHeight, SkillsScreen.BORDER);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (SkillKeys.OPEN_JOURNAL.matches(keyCode, scanCode) && (renameBox == null || !renameBox.isFocused())) {
            onClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_PAGE_UP || keyCode == GLFW.GLFW_KEY_PAGE_DOWN) {
            scrollBy(keyCode == GLFW.GLFW_KEY_PAGE_UP ? -page : page);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
