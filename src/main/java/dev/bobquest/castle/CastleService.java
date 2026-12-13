package dev.bobquest.castle;

import java.util.HashSet;
import java.util.List;
import java.util.Map;

import dev.bobquest.Bobquest;
import dev.bobquest.artifact.Artifact;
import dev.bobquest.artifact.ArtifactHunt;
import dev.bobquest.discovery.Discovery;
import dev.bobquest.discovery.Place;
import dev.bobquest.economy.Coins;
import dev.bobquest.journal.Travel;
import dev.bobquest.network.CastleStatePayload;
import dev.bobquest.structure.gen.Blueprint;
import dev.bobquest.structure.gen.BuildingPlacer;
import dev.bobquest.town.TownService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Building the castle and everything the group does with it: finding it, working through a wing's
 * goals, and buying furniture. The castle belongs to everyone and progress is never lost.
 */
public final class CastleService {
    /** The castle as a discovered place; its name is {@code place.bobquest.castle}. */
    public static final ResourceLocation PLACE = Bobquest.id("castle");
    /** How close a player must stand to the steward's table to use it. */
    public static final double USE_RANGE = 8.0;
    /** Show clients the change, but don't let half-placed neighbours react or drop items. */
    static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final byte MAP_SCALE = 3;

    private CastleService() {
    }

    // ---- Building ----

    /** Finds a site near spawn and builds the ruin there. Returns whether there was a site. */
    public static boolean buildNearSpawn(ServerLevel level, RandomSource random) {
        CastleSite.Site site = CastleSite.find(level, random);
        if (site == null) {
            return false;
        }
        build(level, site.gate(), site.front());
        return true;
    }

    /** Builds the ruined castle with its gate at {@code gate}, starting over if there was one before. */
    public static Castle build(ServerLevel level, BlockPos gate, Direction front) {
        Castle castle = Castle.get(level.getServer());
        castle.clear();
        castle.moveTo(gate, front);
        castle.pedestals = true;
        CastleSite.level(level, gate, front);
        place(level, castle, CastleBuilds.grounds(false));
        for (CastleWing wing : CastleWing.values()) {
            placeWing(level, castle, wing);
        }
        changed(level.getServer());
        Travel.changed(level.getServer());
        Bobquest.LOGGER.info("Built the castle with its gate at {}, facing {}", gate, front);
        return castle;
    }

    /** Places a wing as its current stage, moving players out of the way of new walls. */
    private static void placeWing(ServerLevel level, Castle castle, CastleWing wing) {
        place(level, castle, CastleBuilds.wing(wing, castle.stage(wing), castle.chosen));
        clearOut(level, castle);
    }

    private static void clearOut(ServerLevel level, Castle castle) {
        for (ServerPlayer player : level.players()) {
            if (castle.contains(level, player.blockPosition()) && !player.isSpectator() && !level.noCollision(player)) {
                BlockPos safe = castle.world(CastleBuilds.COURTYARD);
                player.stopRiding();
                player.teleportTo(safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5);
            }
        }
    }

    private static void place(ServerLevel level, Castle castle, Blueprint blueprint) {
        BuildingPlacer.Layout layout = BuildingPlacer.layout(blueprint, castle.gate, castle.front);
        layout.template().placeInWorld(level, layout.origin(), layout.origin(),
                new StructurePlaceSettings().setRotation(layout.rotation()), RandomSource.create(1), PLACE_FLAGS);
    }

    // ---- Finding it ----

    /** A player has reached the castle: the first one finds it for the whole server. */
    static void reached(ServerPlayer player, Castle castle) {
        if (!castle.found) {
            castle.found = true;
            castle.foundBy = player.getGameProfile().getName();
            castle.setDirty();
            broadcast(player.server, Component.translatable("bobquest.castle.found", player.getDisplayName(), name()));
            changed(player.server);
            Travel.changed(player.server);
        }
        Discovery.discover(player, new Place(player.level().dimension(), PLACE,
                new ChunkPos(castle.world(CastleBuilds.CENTER)).toLong()));
    }

    public static Component name() {
        return Place.name(PLACE).copy().withStyle(ChatFormatting.GOLD);
    }

    /** A copy of the map to the castle. Everyone's copies are the same map, so they fill in together. */
    public static ItemStack map(ServerLevel level, Castle castle) {
        BlockPos middle = castle.world(CastleBuilds.CENTER);
        ItemStack stack;
        if (castle.mapId < 0) {
            stack = MapItem.create(level, middle.getX(), middle.getZ(), MAP_SCALE, true, true);
            MapItem.renderBiomePreviewMap(level, stack);
            castle.mapId = stack.get(DataComponents.MAP_ID).id();
            castle.setDirty();
        } else {
            stack = new ItemStack(Items.FILLED_MAP);
            stack.set(DataComponents.MAP_ID, new MapId(castle.mapId));
        }
        MapItemSavedData.addTargetDecoration(stack, middle, "+", MapDecorationTypes.RED_X);
        stack.set(DataComponents.ITEM_NAME, Component.translatable("bobquest.castle.map"));
        stack.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("bobquest.castle.map_lore")
                .withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(true)))));
        return stack;
    }

    /** Gives a player the map to the castle the first time they're in a world that has one. */
    public static boolean giveMap(ServerPlayer player) {
        Castle castle = Castle.get(player.server);
        if (!castle.exists() || !castle.mapGiven.add(player.getUUID())) {
            return false;
        }
        castle.setDirty();
        ItemHandlerHelper.giveItemToPlayer(player, map(player.server.overworld(), castle));
        player.displayClientMessage(Component.translatable("bobquest.castle.map_given").withStyle(ChatFormatting.YELLOW), false);
        return true;
    }

    // ---- Goals ----

    /** Something happened that castle goals may count (a kill on the grounds, a meal, a discovery). */
    public static void record(MinecraftServer server, CastleGoal.Type type, int amount) {
        Castle castle = Castle.get(server);
        if (!castle.exists() || !castle.found()) {
            return;
        }
        for (CastleWing wing : CastleWing.values()) {
            CastleWing.Stage stage = castle.current(wing);
            if (stage == null || !castle.workable(wing)) {
                continue;
            }
            boolean counted = false;
            for (int i = 0; i < stage.goals().size(); i++) {
                if (stage.goals().get(i).type() == type) {
                    counted |= advance(server, castle, wing, i, amount) > 0;
                }
            }
            if (counted) {
                finishIfDone(server, castle, wing);
                changed(server);
            }
        }
    }

    /** Counts up to {@code amount} towards a goal, telling everyone when it's done. Returns how much counted. */
    private static int advance(MinecraftServer server, Castle castle, CastleWing wing, int index, int amount) {
        CastleGoal goal = castle.current(wing).goals().get(index);
        int counted = Math.min(amount, goal.count() - castle.count(wing, index));
        if (counted <= 0) {
            return 0;
        }
        castle.add(wing, index, counted);
        if (castle.count(wing, index) >= goal.count()) {
            broadcast(server, Component.translatable("bobquest.castle.goal_done", wing.displayName(), goal.displayName())
                    .withStyle(ChatFormatting.GRAY));
        }
        return counted;
    }

    /**
     * Hands over whatever the player carries that the wing's current stage still needs, items and
     * coins. Returns how many items and copper were taken.
     */
    public static int deliver(ServerPlayer player, CastleWing wing) {
        Castle castle = Castle.get(player.server);
        CastleWing.Stage stage = castle.current(wing);
        if (!castle.exists() || stage == null || !castle.workable(wing)) {
            return 0;
        }
        int taken = 0;
        for (int i = 0; i < stage.goals().size(); i++) {
            CastleGoal goal = stage.goals().get(i);
            int given = take(player, goal, goal.count() - castle.count(wing, i));
            if (given > 0) {
                advance(player.server, castle, wing, i, given);
                taken += given;
            }
        }
        if (taken > 0) {
            player.getInventory().setChanged();
            player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.BLOCKS, 1.0f, 1.0f);
            finishIfDone(player.server, castle, wing);
            changed(player.server);
        }
        return taken;
    }

    /** Takes up to {@code missing} of what a goal wants from the player. Returns how much. */
    private static int take(ServerPlayer player, CastleGoal goal, int missing) {
        if (goal.type() == CastleGoal.Type.COINS) {
            int coins = Math.min(missing, Coins.total(player));
            return coins > 0 && Coins.take(player, coins) ? coins : 0;
        }
        if (goal.type() != CastleGoal.Type.DELIVER) {
            return 0;
        }
        Inventory inventory = player.getInventory();
        int given = 0;
        for (int slot = 0; slot < inventory.getContainerSize() && given < missing; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && goal.ingredient().test(stack)) {
                int n = Math.min(missing - given, stack.getCount());
                stack.shrink(n);
                given += n;
            }
        }
        return given;
    }

    private static void finishIfDone(MinecraftServer server, Castle castle, CastleWing wing) {
        CastleWing.Stage stage = castle.current(wing);
        for (int i = 0; i < stage.goals().size(); i++) {
            if (castle.count(wing, i) < stage.goals().get(i).count()) {
                return;
            }
        }
        finishStage(server, wing);
    }

    /** Completes the wing's current stage whatever its goals, rebuilds it and tells everyone. Returns false if nothing is left. */
    public static boolean finishStage(MinecraftServer server, CastleWing wing) {
        Castle castle = Castle.get(server);
        CastleWing.Stage stage = castle.current(wing);
        if (!castle.exists() || stage == null) {
            return false;
        }
        setStage(server, wing, castle.stage(wing) + 1);
        broadcast(server, Component.translatable("bobquest.castle.stage_done." + wing.id() + "." + stage.key()).withStyle(ChatFormatting.YELLOW));
        if (castle.restored(wing)) {
            broadcast(server, Component.translatable("bobquest.castle.restored", wing.displayName().copy().withStyle(ChatFormatting.GOLD),
                    Component.translatable("bobquest.castle.unlock." + wing.id())));
            if (castle.whole()) {
                broadcast(server, Component.translatable("bobquest.castle.whole", name()).withStyle(ChatFormatting.YELLOW));
            }
        }
        ServerLevel level = server.overworld();
        BlockPos p = castle.world(CastleBuilds.STEWARD);
        level.playSound(null, p, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1.0f, 0.8f);
        level.playSound(null, p, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.7f, 0.7f);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX() + 0.5, p.getY() + 1.5, p.getZ() + 0.5, 60, 1.0, 0.8, 1.0, 0.4);
        return true;
    }

    /** Puts a wing at a stage (0 is the ruin) with none of that stage's goals started, and rebuilds it. */
    public static void setStage(MinecraftServer server, CastleWing wing, int stage) {
        Castle castle = Castle.get(server);
        boolean whole = castle.whole();
        castle.setStage(wing, stage);
        placeWing(server.overworld(), castle, wing);
        if (castle.whole() != whole) {
            place(server.overworld(), castle, CastleBuilds.grounds(!whole));
            // Castles from before 0.0.8 lack the piece of side wall that belongs to the gatehouse.
            place(server.overworld(), castle, CastleBuilds.wing(CastleWing.GATEHOUSE, castle.stage(CastleWing.GATEHOUSE), castle.chosen));
            clearOut(server.overworld(), castle);
        }
        CastleUpkeep.tidy(server.overworld(), castle);
        changed(server);
        Travel.changed(server);
    }

    /** Forgets the castle, leaving its blocks. What's in the vault drops at the vault's door. */
    public static void forget(MinecraftServer server) {
        Castle castle = Castle.get(server);
        if (castle.exists()) {
            Containers.dropContents(server.overworld(), castle.world(CastleRooms.VAULT.west()), castle.vault());
        }
        castle.clear();
        changed(server);
        Travel.changed(server);
    }

    // ---- Furniture ----

    /** Switches a furniture slot to an option, buying it first if the castle doesn't own it. Returns whether it changed. */
    public static boolean furnish(ServerPlayer player, CastleDecor slot, int option) {
        Castle castle = Castle.get(player.server);
        if (!castle.exists() || !castle.restored(slot.wing()) || option < 0 || option >= slot.options().size()
                || castle.chosen(slot) == option) {
            return false;
        }
        CastleDecor.Option wanted = slot.option(option);
        if (!castle.owns(slot, option)) {
            if (!Coins.take(player, wanted.cost())) {
                player.displayClientMessage(Component.translatable("bobquest.castle.cant_afford").withStyle(ChatFormatting.RED), true);
                return false;
            }
            castle.owned.computeIfAbsent(slot, s -> new HashSet<>()).add(wanted.id());
        }
        castle.chosen.put(slot, option);
        castle.setDirty();
        ServerLevel level = player.server.overworld();
        Rotation rotation = BuildingPlacer.rotation(castle.front);
        Map<BlockPos, BlockState> blocks = CastleBuilds.decor(slot, option);
        blocks.forEach((local, state) -> level.setBlock(castle.world(local), state.rotate(rotation), PLACE_FLAGS));
        // Then let panes join up with each other and the wall.
        blocks.keySet().forEach(local -> {
            BlockPos pos = castle.world(local);
            level.setBlock(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos), PLACE_FLAGS);
        });
        player.level().playSound(null, player.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1.0f, 1.0f);
        changed(player.server);
        return true;
    }

    // ---- Artifacts ----

    /** Puts the pedestals in the courtyard of a castle from before there were any. */
    public static void addPedestals(ServerLevel level, Castle castle) {
        if (castle.exists() && !castle.pedestals) {
            place(level, castle, CastleStatues.pedestals());
            castle.pedestals = true;
            castle.setDirty();
            clearOut(level, castle);
        }
    }

    /** Whether this is the castle's own pedestal for the artifact. */
    private static boolean isPedestal(ServerPlayer player, Castle castle, BlockPos pos, Artifact artifact) {
        return castle.contains(player.level(), pos) && pos.equals(castle.world(CastleStatues.spot(artifact)));
    }

    /**
     * A player uses a pedestal with an artifact in hand: the right one is taken and its statue
     * rises for good. Returns whether it did.
     */
    public static boolean offerArtifact(ServerPlayer player, BlockPos pos, Artifact wanted, ItemStack stack) {
        Castle castle = Castle.get(player.server);
        Artifact offered = Artifact.of(stack);
        if (offered == null || !isPedestal(player, castle, pos, wanted)) {
            return false;
        }
        if (castle.has(wanted)) {
            readPedestal(player, pos, wanted);
            return false;
        }
        if (offered != wanted) {
            player.displayClientMessage(Component.translatable("bobquest.artifact.wrong_pedestal", offered.displayName()), true);
            return false;
        }
        List<String> with = player.serverLevel().players().stream()
                .filter(p -> p != player && !p.isSpectator() && castle.contains(p.level(), p.blockPosition()))
                .map(p -> p.getGameProfile().getName()).sorted().toList();
        stack.shrink(1);
        setArtifact(player.server, wanted, player.getGameProfile().getName(), with);
        broadcast(player.server, Component.translatable("bobquest.artifact.placed", player.getDisplayName(), wanted.displayName(),
                castle.artifactCount(), Artifact.values().length).withStyle(ChatFormatting.YELLOW));
        if (wanted.hidden()) {
            broadcast(player.server, wanted.bonus());
        }
        ServerLevel level = player.serverLevel();
        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0f, 0.9f);
        level.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1.0f, 1.0f);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.getX() + 0.5, pos.getY() + 2.5, pos.getZ() + 0.5, 80, 0.8, 1.2, 0.8, 0.3);
        return true;
    }

    /** Raises an artifact's statue and remembers who brought it, or takes it down again if {@code by} is null. */
    public static void setArtifact(MinecraftServer server, Artifact artifact, String by, List<String> with) {
        Castle castle = Castle.get(server);
        ServerLevel level = server.overworld();
        castle.setArtifact(artifact, by == null ? null : new Castle.Brought(by, List.copyOf(with), level.getDayTime() / 24000 + 1));
        ArtifactHunt.get(server).reset(artifact);
        place(level, castle, CastleStatues.statue(artifact, by != null));
        clearOut(level, castle);
    }

    /** Tells a player what an empty pedestal says ({@link ArtifactHunt#inscription}), or who brought the artifact on a full one. */
    public static void readPedestal(ServerPlayer player, BlockPos pos, Artifact artifact) {
        Castle castle = Castle.get(player.server);
        if (!isPedestal(player, castle, pos, artifact)) {
            return;
        }
        Castle.Brought brought = castle.brought(artifact);
        if (brought == null) {
            player.sendSystemMessage(ArtifactHunt.get(player.server).inscription(artifact));
            return;
        }
        if (brought.with().isEmpty()) {
            player.sendSystemMessage(Component.translatable("bobquest.artifact.plaque", artifact.displayName(), brought.by(), brought.day()));
        } else {
            player.sendSystemMessage(Component.translatable("bobquest.artifact.plaque_with", artifact.displayName(), brought.by(),
                    brought.day(), String.join(", ", brought.with())));
        }
        if (artifact.hidden()) {
            player.sendSystemMessage(artifact.bonus());
        }
    }

    // ---- Telling players ----

    /** Opens the steward's screen, if this is the castle's table. */
    static void openSteward(ServerPlayer player, BlockPos pos) {
        Castle castle = Castle.get(player.server);
        if (castle.contains(player.level(), pos) && pos.equals(castle.world(CastleBuilds.STEWARD))) {
            reached(player, castle);
            send(player, CastleStatePayload.OPEN);
        }
    }

    /** Whether the player stands by the steward's table. */
    public static boolean atSteward(ServerPlayer player) {
        Castle castle = Castle.get(player.server);
        return castle.contains(player.level(), player.blockPosition())
                && player.distanceToSqr(castle.world(CastleBuilds.STEWARD).getCenter()) <= USE_RANGE * USE_RANGE;
    }

    public static void send(ServerPlayer player, int open) {
        if (TownService.canSend(player)) {
            PacketDistributor.sendToPlayer(player, CastleStatePayload.of(Castle.get(player.server), open));
        }
    }

    /** Progress changed: refreshes everyone's journal and any open steward screen. */
    public static void changed(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            send(player, CastleStatePayload.SYNC);
        }
    }

    private static void broadcast(MinecraftServer server, Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }
}
