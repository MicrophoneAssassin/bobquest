package dev.bobquest.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import dev.bobquest.network.PartyActionPayload;
import dev.bobquest.network.PartyActionPayload.Action;
import dev.bobquest.network.PartyStatePayload;
import dev.bobquest.party.PartyRole;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.tooltip.BelowOrAboveWidgetTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The party screen (O). Left: the five roles; click one to play it. Right: your party's members
 * (the leader can remove them), invites you've had, and the players online you can invite.
 * Also opens by itself to ask a new party member for their role, and then closes once they pick one.
 * Rebuilds itself whenever the server sends a new party state.
 */
public class PartyScreen extends BobquestScreen {
    private static final int ROLE_HEIGHT = 32;
    private static final int ROLE_GAP = 4;
    private static final int ROW = 16;
    private static final int MAX_ROWS = 6;

    private record Text(int x, int y, FormattedCharSequence text, int color) {
        Text(int x, int y, Component text, int color) {
            this(x, y, text.getVisualOrderText(), color);
        }
    }

    /** Whether the screen opened by itself to ask for a role. */
    private final boolean prompt;
    private int memberPage;
    private PartyStatePayload state;
    private final List<Text> texts = new ArrayList<>();
    private int roleLeft;
    private int roleWidth;
    private int top;
    private int listLeft;
    private int listWidth;
    /** Where the longer of the two columns ends. */
    private int bottom;
    private final SpotButton[] roles = new SpotButton[PartyRole.values().length];

    public PartyScreen(boolean prompt) {
        super(Component.translatable("bobquest.screen.party"));
        this.prompt = prompt;
    }

    @Override
    protected void init() {
        state = PartyStatePayload.latest;
        texts.clear();
        int total = Math.min(width - 20, 420);
        roleWidth = Math.min(190, total / 2 - 6);
        listWidth = total - roleWidth - 12;
        roleLeft = (width - total) / 2;
        listLeft = roleLeft + roleWidth + 12;
        top = Math.max(40, (height - (5 * (ROLE_HEIGHT + ROLE_GAP))) / 2 + 10);

        for (PartyRole role : PartyRole.values()) {
            roles[role.ordinal()] = addRenderableWidget(new SpotButton(roleLeft, roleY(role.ordinal()), roleWidth, ROLE_HEIGHT,
                    role.displayName(), () -> {
                        if (role != state.role()) {
                            send(PartyActionPayload.pick(role));
                        }
                    }));
        }

        UUID me = minecraft.player.getUUID();
        int y = top - 14;
        texts.add(new Text(listLeft, y, Component.translatable("bobquest.screen.party.members"), SkillsScreen.GRAY));
        y += 12;
        if (!state.inParty()) {
            y = wrapped(y + 4, Component.translatable("bobquest.screen.party.alone"), SkillsScreen.GRAY) + 4;
        }
        boolean leader = state.isLeader(me);
        // Everyone who ever joined stays a member, so who's online comes first and long lists get pages.
        List<PartyStatePayload.Member> members = new ArrayList<>(state.members());
        members.sort(Comparator.comparing(m -> !m.online()));
        int pages = Math.max(1, (members.size() + MAX_ROWS - 1) / MAX_ROWS);
        memberPage %= pages;
        for (PartyStatePayload.Member m : members.subList(memberPage * MAX_ROWS, Math.min(members.size(), (memberPage + 1) * MAX_ROWS))) {
            Component name = Component.literal(font.plainSubstrByWidth((m.leader() ? "★ " : "") + m.name(), listWidth / 2 - 4));
            texts.add(new Text(listLeft, y + 4, name, m.online() ? SkillsScreen.WHITE : 0xFF707070));
            Component role = m.role() == null ? Component.translatable("bobquest.role.none") : m.role().displayName();
            texts.add(new Text(listLeft + listWidth / 2, y + 4, role, m.role() == null ? 0xFF707070 : m.role().color()));
            if (leader && !m.id().equals(me)) {
                addRenderableWidget(Button.builder(Component.literal("✕"), b -> send(PartyActionPayload.on(Action.KICK, m.id())))
                        .bounds(listLeft + listWidth - 16, y, 16, 14)
                        .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("bobquest.screen.party.kick", m.name())))
                        .build());
            }
            y += ROW;
        }
        if (state.inParty()) {
            addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.party.leave"), b -> send(PartyActionPayload.leave()))
                    .bounds(listLeft, y + 2, 80, 16).build());
            if (pages > 1) {
                addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.party.page", memberPage + 1, pages), b -> {
                    memberPage++;
                    rebuildWidgets();
                }).bounds(listLeft + listWidth - 60, y + 2, 60, 16).build());
            }
            y += ROW + 8;
        }

        if (!state.invites().isEmpty()) {
            y += 4;
            texts.add(new Text(listLeft, y, Component.translatable("bobquest.screen.party.invites"), SkillsScreen.GOLD));
            y += 12;
            for (PartyStatePayload.Invite invite : state.invites()) {
                texts.add(new Text(listLeft, y + 4, Component.literal(invite.name()), SkillsScreen.WHITE));
                addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.party.accept"), b -> send(PartyActionPayload.on(Action.ACCEPT, invite.from())))
                        .bounds(listLeft + listWidth - 104, y, 50, 14).build());
                addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.party.decline"), b -> send(PartyActionPayload.on(Action.DECLINE, invite.from())))
                        .bounds(listLeft + listWidth - 50, y, 50, 14).build());
                y += ROW;
            }
        }

        y += 4;
        texts.add(new Text(listLeft, y, Component.translatable("bobquest.screen.party.online"), SkillsScreen.GRAY));
        y += 12;
        int shown = 0;
        List<PlayerInfo> others = new ArrayList<>();
        if (minecraft.getConnection() != null) {
            for (PlayerInfo info : minecraft.getConnection().getOnlinePlayers()) {
                UUID id = info.getProfile().getId();
                if (!id.equals(me) && !state.isMember(id)) {
                    others.add(info);
                }
            }
        }
        others.sort((a, b) -> a.getProfile().getName().compareToIgnoreCase(b.getProfile().getName()));
        if (others.isEmpty()) {
            y = wrapped(y + 4, Component.translatable("bobquest.screen.party.nobody"), 0xFF707070);
        }
        for (PlayerInfo info : others) {
            if (shown++ >= MAX_ROWS) {
                texts.add(new Text(listLeft, y + 4, Component.translatable("bobquest.screen.party.more", others.size() - MAX_ROWS), 0xFF707070));
                y += ROW;
                break;
            }
            UUID id = info.getProfile().getId();
            texts.add(new Text(listLeft, y + 4, Component.literal(info.getProfile().getName()), SkillsScreen.WHITE));
            addRenderableWidget(Button.builder(Component.translatable("bobquest.screen.party.invite"), b -> {
                        send(PartyActionPayload.on(Action.INVITE, id));
                        b.active = false;
                    })
                    .bounds(listLeft + listWidth - 50, y, 50, 14).build());
            y += ROW;
        }
        bottom = Math.max(y, roleY(roles.length - 1) + ROLE_HEIGHT);
    }

    /** Adds text wrapped to the right column's width; returns the y below it. */
    private int wrapped(int y, Component text, int color) {
        for (FormattedCharSequence line : font.split(text, listWidth)) {
            texts.add(new Text(listLeft, y, line, color));
            y += 10;
        }
        return y;
    }

    @Override
    public void tick() {
        if (PartyStatePayload.latest != state) {
            if (prompt && PartyStatePayload.latest.role() != null) {
                onClose();
                return;
            }
            rebuildWidgets();
        }
    }

    private static void send(PartyActionPayload payload) {
        PacketDistributor.sendToServer(payload);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        backing(graphics, roleLeft - 8, top - 42, listLeft + listWidth + 8, bottom + 6);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, top - 36, SkillsScreen.WHITE);
        graphics.drawString(font, Component.translatable("bobquest.screen.party.roles"), roleLeft, top - 14, SkillsScreen.GRAY);
        graphics.drawCenteredString(font, status(), width / 2, top - 24, state.role() == null || buffOn() ? SkillsScreen.GOLD : SkillsScreen.GRAY);

        List<FormattedCharSequence> tooltip = null;
        SpotButton tooltipSpot = null;
        for (PartyRole role : PartyRole.values()) {
            SpotButton spot = roles[role.ordinal()];
            int y = spot.getY();
            boolean hover = lit(spot);
            boolean picked = role == state.role();
            graphics.fill(roleLeft, y, roleLeft + roleWidth, y + ROLE_HEIGHT, hover ? SkillsScreen.PANEL_HOVER : SkillsScreen.PANEL);
            graphics.fill(roleLeft, y, roleLeft + 3, y + ROLE_HEIGHT, role.color());
            graphics.renderOutline(roleLeft, y, roleWidth, ROLE_HEIGHT, hover ? SkillsScreen.WHITE : picked ? role.color() : SkillsScreen.BORDER);
            graphics.drawString(font, role.displayName(), roleLeft + 8, y + 4, role.color());
            if (picked) {
                Component mark = Component.translatable("bobquest.screen.party.playing");
                graphics.drawString(font, mark, roleLeft + roleWidth - 5 - font.width(mark), y + 4, SkillsScreen.GOLD);
            }
            List<FormattedCharSequence> lines = font.split(FormattedText.of(role.description().getString()), roleWidth - 12);
            for (int l = 0; l < Math.min(2, lines.size()); l++) {
                graphics.drawString(font, lines.get(l), roleLeft + 8, y + 14 + l * 9, SkillsScreen.GRAY);
            }
            if (hover && lines.size() > 2 && (tooltip == null || spot.isHovered())) {
                tooltip = font.split(role.description(), 200);
                tooltipSpot = spot;
            }
        }
        for (Text text : texts) {
            graphics.drawString(font, text.text(), text.x(), text.y(), text.color());
        }
        if (tooltip != null) {
            graphics.renderTooltip(font, tooltip, tooltipSpot.isHovered() ? DefaultTooltipPositioner.INSTANCE
                    : new BelowOrAboveWidgetTooltipPositioner(tooltipSpot.getRectangle()), mouseX, mouseY);
        }
    }

    private boolean buffOn() {
        return state.members().stream().anyMatch(m -> m.online() && !m.id().equals(minecraft.player.getUUID()));
    }

    private Component status() {
        if (state.role() == null) {
            return Component.translatable("bobquest.screen.party.pick");
        }
        if (!state.inParty()) {
            return Component.translatable("bobquest.screen.party.status_alone");
        }
        return Component.translatable(buffOn() ? "bobquest.screen.party.status_on" : "bobquest.screen.party.status_waiting");
    }

    private int roleY(int index) {
        return top + index * (ROLE_HEIGHT + ROLE_GAP);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (SkillKeys.OPEN_PARTY.matches(keyCode, scanCode)) {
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
