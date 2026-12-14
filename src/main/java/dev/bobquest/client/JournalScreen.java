package dev.bobquest.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

import org.lwjgl.glfw.GLFW;

import dev.bobquest.castle.CastleGoal;
import dev.bobquest.discovery.Place;
import dev.bobquest.journal.PagesData;
import dev.bobquest.journal.PinColor;
import dev.bobquest.journal.TravelPoint;
import dev.bobquest.journal.Waystones;
import dev.bobquest.network.JournalActionPayload;
import dev.bobquest.network.BountyActionPayload;
import dev.bobquest.network.BountyStatePayload;
import dev.bobquest.network.CastleStatePayload;
import dev.bobquest.network.JournalEditPayload;
import dev.bobquest.network.JournalPagesPayload;
import dev.bobquest.network.JournalStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The journal (J). Tabs: Places (what you've discovered), Towns (every claimed town), Castle (its wings and goals), Jobs (from
 * bounty boards, with a button to give one up), Travel
 * (the travel points you know), Pins (spots you marked yourself) and Notes. Each row shows how far away it is and which way. Opened at a
 * waystone or a level 3 charter, the Travel tab has a Go button per point, and the owner of the
 * waystone can rename it. Rebuilds itself whenever the server sends a new journal, except while a
 * pin or note is open for editing. That one is saved by Done, and by leaving it any other way.
 */
public class JournalScreen extends BobquestScreen {
    public enum Tab {
        PLACES, TOWNS, CASTLE, JOBS, TRAVEL, PINS, NOTES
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

    /** One line of a tab: what it is, where, and its key (travel tab) or id (pins). */
    private record Row(Component name, ResourceLocation dimension, int x, int z, String key, int color) {
    }

    /** The pin or note that's open, with what has been typed so far. Id 0 is a new note. */
    private static final class Edit {
        final boolean note;
        final int id;
        final String textBefore;
        final PinColor colorBefore;
        String text;
        PinColor color;

        Edit(boolean note, int id, String text, PinColor color) {
            this.note = note;
            this.id = id;
            this.textBefore = text;
            this.colorBefore = color;
            this.text = text;
            this.color = color;
        }
    }

    /** The job whose give up button was pressed once; a second press does it. */
    private String givingUp = "";
    private JournalStatePayload state;
    private JournalPagesPayload pages;
    private Edit edit;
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
    /** The text of a new note, so that you can start typing right away. */
    private MultiLineEditBox newNoteBox;
    /** The name typed for the next pin, and its color. */
    private String pinName = "";
    private static PinColor pinColor = PinColor.YELLOW;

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
            screen.refresh();
        }
        if (ModList.get().isLoaded("journeymap")) {
            dev.bobquest.journal.compat.JourneyMapMarkers.refresh(state);
        }
    }

    /** Called on the client whenever the server sends the player's pins and notes. */
    public static void pagesReceived() {
        if (Minecraft.getInstance().screen instanceof JournalScreen screen) {
            screen.refresh();
        }
        if (ModList.get().isLoaded("journeymap")) {
            dev.bobquest.journal.compat.JourneyMapMarkers.refresh(JournalStatePayload.latest);
        }
    }

    /** Shows what the server sent. Not while editing, which would move the cursor: closing the editor shows it then. */
    private void refresh() {
        if (edit == null) {
            keep();
            rebuildWidgets();
        }
    }

    /** The castle's state changed while the journal is open. */
    void castleChanged() {
        if (tab == Tab.CASTLE) {
            rebuildWidgets();
        }
    }

    /** The player's jobs changed while the journal is open. */
    void jobsChanged() {
        if (tab == Tab.JOBS && edit == null) {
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
        pages = JournalPagesPayload.latest;
        lastTab = tab;
        texts.clear();
        renameBox = null;
        newNoteBox = null;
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
                        saveEdit();
                        tab = t;
                        scroll = 0;
                        givingUp = "";
                        rebuildWidgets();
                    })
                    .bounds(left + i * (tabWidth + 4), top - 24, tabWidth, 18).build());
            b.active = t != tab || edit != null;
        }

        int y = top + 6;
        if (tab == Tab.CASTLE) {
            castle(y);
            return;
        }
        if (edit != null) {
            if (edit.note) {
                noteEditor(y);
            } else {
                pinEditor(y);
            }
            return;
        }
        if (tab == Tab.NOTES) {
            notes(y);
            return;
        }
        if (tab == Tab.JOBS) {
            jobs(y);
            return;
        }
        List<Row> rows = rows();
        boolean traveling = tab == Tab.TRAVEL && !state.from().isEmpty();
        int buttonWidth = traveling || tab == Tab.PINS ? 40 : 0;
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
        int bottom = top + panelHeight - (tab == Tab.PINS || (tab == Tab.TRAVEL && state.canRename()) ? 28 : 6);
        int visible = Math.max(1, (bottom - y) / ROW);
        scroll = Mth.clamp(scroll, 0, Math.max(0, rows.size() - visible));
        if (rows.isEmpty()) {
            texts.add(new Text(left + 6, y + 4, Component.translatable("bobquest.screen.journal.empty." + tab.name().toLowerCase()), DIM_TEXT));
        }
        for (int i = scroll; i < Math.min(rows.size(), scroll + visible); i++) {
            Row row = rows.get(i);
            int nameWidth = panelWidth - 12 - 110 - buttonWidth;
            texts.add(new Text(left + 6, y + 4, Component.literal(font.plainSubstrByWidth(row.name().getString(), nameWidth)), row.color()));
            Component where = where(row);
            int whereRight = left + panelWidth - 6 - buttonWidth;
            texts.add(new Text(whereRight - font.width(where), y + 4, where, SkillsScreen.GRAY));
            if (tab == Tab.PINS) {
                openButton(y, "bobquest.screen.journal.edit", row.name().getString(), () -> openPin(Integer.parseInt(row.key())));
            } else if (traveling) {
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

        if (tab == Tab.PINS) {
            newPin(top + panelHeight - 22);
        } else if (tab == Tab.TRAVEL && state.canRename()) {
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
        if (newNoteBox != null) {
            setInitialFocus(newNoteBox);
        }
    }

    // ---- Pins and notes ----

    /** The small button at the end of a pin's or note's row. */
    private void openButton(int y, String label, String of, Runnable open) {
        addRenderableWidget(Button.builder(Component.translatable(label), b -> open.run())
                .bounds(left + panelWidth - 42, y, 36, 14)
                .tooltip(Tooltip.create(Component.translatable(label + "_tip", of)))
                .build());
    }

    private void openPin(int id) {
        for (PagesData.Pin pin : pages.pins()) {
            if (pin.id() == id) {
                open(new Edit(false, id, pin.name(), pin.color()));
                return;
            }
        }
    }

    private void open(Edit opened) {
        edit = opened;
        rebuildWidgets();
    }

    /** The bottom line of the Pins tab: a name, a color, and the button that pins where the player stands. */
    private void newPin(int y) {
        EditBox box = pinNameBox(y, panelWidth - 152, pinName, s -> pinName = s);
        box.setHint(Component.translatable("bobquest.screen.journal.pin_name").withColor(DIM_TEXT));
        colorButton(left + panelWidth - 140, y, pinColor, c -> pinColor = c);
        addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.journal.pin_here"), b -> {
                    send(JournalEditPayload.Action.SAVE_PIN, 0, pinName, pinColor);
                    box.setValue(""); // which empties pinName too
                })
                .bounds(left + panelWidth - 66, y, 60, 16)
                .tooltip(Tooltip.create(Component.translatable("bobquest.screen.journal.pin_here_tip")))
                .build()).active = pages.pins().size() < PagesData.MAX_PINS;
    }

    private EditBox pinNameBox(int y, int boxWidth, String value, Consumer<String> typed) {
        EditBox box = new EditBox(font, left + 6, y, boxWidth, 16, Component.translatable("bobquest.screen.journal.pin_name"));
        box.setMaxLength(PagesData.MAX_PIN_NAME);
        box.setValue(value);
        box.setResponder(typed);
        return addRenderableWidget(box);
    }

    /** A button that goes through the pin colors. It only changes itself, so nothing typed is disturbed. */
    private void colorButton(int x, int y, PinColor start, Consumer<PinColor> picked) {
        PinColor[] color = {start};
        addRenderableWidget(Button.builder(colorName(start), b -> {
                    color[0] = color[0].next();
                    b.setMessage(colorName(color[0]));
                    picked.accept(color[0]);
                })
                .bounds(x, y, 70, 16)
                .tooltip(Tooltip.create(Component.translatable("bobquest.screen.journal.color_tip")))
                .build());
    }

    private static Component colorName(PinColor color) {
        return Component.translatable("color.minecraft." + color.getSerializedName()).withColor(color.textColor());
    }

    private void pinEditor(int y) {
        pinNameBox(y, panelWidth - 86, edit.text, s -> edit.text = s);
        colorButton(left + panelWidth - 76, y, edit.color, c -> edit.color = c);
        for (PagesData.Pin pin : pages.pins()) {
            if (pin.id() == edit.id) {
                texts.add(new Text(left + 6, y + 24, Component.translatable("bobquest.screen.journal.pin_at",
                        pin.pos().getX(), pin.pos().getY(), pin.pos().getZ(), dimensionName(pin.dimension().location())), SkillsScreen.GRAY));
            }
        }
        editorButtons(JournalEditPayload.Action.REMOVE_PIN);
    }

    private void noteEditor(int y) {
        // The scroll bar is drawn outside the box, on its right.
        MultiLineEditBox box = new MultiLineEditBox(font, left + 6, y, panelWidth - 20, panelHeight - 36,
                Component.translatable("bobquest.screen.journal.note_hint"), Component.translatable("bobquest.screen.journal.note"));
        box.setCharacterLimit(PagesData.MAX_NOTE);
        box.setValue(edit.text);
        box.setValueListener(s -> edit.text = s);
        addRenderableWidget(box);
        editorButtons(JournalEditPayload.Action.REMOVE_NOTE);
        if (edit.id == 0) {
            newNoteBox = box;
        }
    }

    /** Done, and Delete, which asks once more unless it's a note that was never saved. */
    private void editorButtons(JournalEditPayload.Action remove) {
        int y = top + panelHeight - 22;
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> {
                    saveEdit();
                    rebuildWidgets();
                })
                .bounds(left + panelWidth - 66, y, 60, 16).build());
        boolean[] asked = {edit.id == 0};
        addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.journal.delete"), b -> {
                    if (!asked[0]) {
                        asked[0] = true;
                        b.setMessage(Component.translatable("bobquest.screen.journal.delete_sure"));
                        return;
                    }
                    if (edit.id != 0) {
                        send(remove, edit.id, "", edit.color);
                    }
                    edit = null;
                    rebuildWidgets();
                })
                .bounds(left + 6, y, 80, 16).build());
    }

    /** Closes the editor, sending what changed. */
    private void saveEdit() {
        Edit done = edit;
        edit = null;
        if (done != null && (!done.text.equals(done.textBefore) || done.color != done.colorBefore)) {
            send(done.note ? JournalEditPayload.Action.SAVE_NOTE : JournalEditPayload.Action.SAVE_PIN, done.id, done.text, done.color);
        }
    }

    private void send(JournalEditPayload.Action action, int id, String text, PinColor color) {
        // The screen also closes when the connection is lost.
        if (minecraft.getConnection() != null) {
            PacketDistributor.sendToServer(new JournalEditPayload(action, id, text, color));
        }
    }

    /** The Notes tab: each note's first line, the last edited on top. */
    private void notes(int y) {
        List<PagesData.Note> notes = pages.notes();
        int visible = Math.max(1, (top + panelHeight - 28 - y) / ROW);
        scroll = Mth.clamp(scroll, 0, Math.max(0, notes.size() - visible));
        if (notes.isEmpty()) {
            texts.add(new Text(left + 6, y + 4, Component.translatable("bobquest.screen.journal.empty.notes"), DIM_TEXT));
        }
        for (PagesData.Note note : notes.subList(scroll, Math.min(notes.size(), scroll + visible))) {
            String first = note.text().lines().findFirst().orElse("");
            String shown = font.plainSubstrByWidth(first, panelWidth - 64);
            if (!shown.equals(first)) {
                shown += "...";
            }
            texts.add(new Text(left + 6, y + 4, Component.literal(shown), SkillsScreen.WHITE));
            openButton(y, "bobquest.screen.journal.open", shown, () -> open(new Edit(true, note.id(), note.text(), PinColor.YELLOW)));
            y += ROW;
        }
        if (notes.size() > visible) {
            page = visible;
            scrollButtons(notes.size() - visible);
            Component more = Component.translatable("bobquest.screen.journal.scroll", scroll + 1, Math.min(notes.size(), scroll + visible), notes.size());
            texts.add(new Text(left + panelWidth - 6 - font.width(more), top + panelHeight + 4, more, DIM_TEXT));
        }
        addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.journal.new_note"), b -> open(new Edit(true, 0, "", PinColor.YELLOW)))
                .bounds(left + panelWidth - 76, top + panelHeight - 22, 70, 16).build()).active = notes.size() < PagesData.MAX_NOTES;
    }

    /** The Jobs tab. There are never more than fit. */
    private void jobs(int y) {
        List<BountyStatePayload.Active> jobs = BountyStatePayload.latest.active();
        if (jobs.isEmpty()) {
            for (FormattedCharSequence line : font.split(Component.translatable("bobquest.screen.journal.empty.jobs"), panelWidth - 12)) {
                texts.add(new Text(left + 6, y + 4, line, DIM_TEXT));
                y += 10;
            }
            return;
        }
        for (BountyStatePayload.Active active : jobs) {
            String id = active.job().id();
            texts.add(new Text(left + 6, y, active.job().title(), SkillsScreen.WHITE));
            texts.add(new Text(left + 6, y + 11, active.done() ? Component.translatable("bobquest.screen.bounty.ready")
                    : BountyScreen.progress(active), active.done() ? BountyScreen.GREEN : SkillsScreen.GRAY));
            boolean sure = givingUp.equals(id);
            addRenderableWidget(Button.builder(Component.translatable(sure ? "bobquest.screen.journal.sure" : "bobquest.screen.journal.give_up"), b -> {
                        if (sure) {
                            PacketDistributor.sendToServer(new BountyActionPayload(BountyActionPayload.Action.ABANDON, BlockPos.ZERO, id));
                        }
                        givingUp = sure ? "" : id;
                        rebuildWidgets();
                    })
                    .bounds(left + panelWidth - 66, y + 1, 60, 16)
                    .tooltip(Tooltip.create(Component.translatable("bobquest.screen.journal.give_up_tip")))
                    .build());
            y += 28;
        }
    }

    /** Leaving the screen any way, also by dying, keeps what was typed. */
    @Override
    public void removed() {
        saveEdit();
        super.removed();
    }

    // ---- Lists ----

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
            case CASTLE, NOTES -> {
            }
            case PINS -> pages.pins().forEach(p -> rows.add(new Row(Component.literal(p.name()), p.dimension().location(), p.pos().getX(), p.pos().getZ(),
                    Integer.toString(p.id()), p.color().textColor())));
            case TRAVEL -> state.points().forEach(p -> rows.add(new Row(Component.literal(p.name()), p.dimension(), p.pos().getX(), p.pos().getZ(), p.key(),
                    p.kind() == TravelPoint.Kind.TOWN ? 0xFF80E080 : p.kind() == TravelPoint.Kind.TAVERN || p.kind() == TravelPoint.Kind.CASTLE ? SkillsScreen.GOLD : 0xFF80D0FF)));
        }
        ResourceLocation here = minecraft.player.level().dimension().location();
        rows.sort(Comparator.comparing((Row r) -> !r.dimension().equals(here)).thenComparingDouble(this::distance));
        return rows;
    }

    private double distance(Row row) {
        return distance(row.x(), row.z());
    }

    private static double distance(int x, int z) {
        Minecraft minecraft = Minecraft.getInstance();
        double dx = x + 0.5 - minecraft.player.getX();
        double dz = z + 0.5 - minecraft.player.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** "312 m NE" in this dimension, or the dimension's name elsewhere. */
    private Component where(Row row) {
        return where(row.dimension(), row.x(), row.z());
    }

    static Component where(ResourceLocation dimension, int x, int z) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!dimension.equals(minecraft.player.level().dimension().location())) {
            return dimensionName(dimension);
        }
        int dist = (int) Math.round(distance(x, z));
        if (dist < 16) {
            return Component.translatable("bobquest.screen.journal.nearby");
        }
        double dx = x + 0.5 - minecraft.player.getX();
        double dz = z + 0.5 - minecraft.player.getZ();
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
        if (JournalStatePayload.latest != state || JournalPagesPayload.latest != pages) {
            refresh();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (edit != null) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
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
        if (SkillKeys.OPEN_JOURNAL.matches(keyCode, scanCode) && !(getFocused() instanceof EditBox) && !(getFocused() instanceof MultiLineEditBox)) {
            onClose();
            return true;
        }
        if (edit == null && (keyCode == GLFW.GLFW_KEY_PAGE_UP || keyCode == GLFW.GLFW_KEY_PAGE_DOWN)) {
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
