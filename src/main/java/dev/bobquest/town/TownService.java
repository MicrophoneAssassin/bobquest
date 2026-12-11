package dev.bobquest.town;

import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.economy.Coins;
import dev.bobquest.network.NicknamePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Founding, managing and growing towns. Towns belong to everyone: any player can deliver to a
 * project, use the town chest and travel. Only the founder (or an operator) renames the town,
 * gives nicknames or takes the charter down.
 */
public final class TownService {
    /** Structures a charter claims: vanilla villages and Bobquest towns. Other mods' villages can join through a datapack. */
    public static final TagKey<Structure> CLAIMABLE = TagKey.create(Registries.STRUCTURE, Bobquest.id("claimable"));
    /** Charters must be this far apart sideways, so two towns never overlap even at the top level. */
    public static final int MIN_DISTANCE = 2 * TownLevel.MAX_RADIUS;
    /** How close a player must stand to a charter to use it. */
    public static final double USE_RANGE = 8.0;

    private TownService() {
    }

    public static Towns towns(MinecraftServer server) {
        return Towns.get(server);
    }

    public static Town at(ServerLevel level, BlockPos pos) {
        return towns(level.getServer()).at(level.dimension(), pos);
    }

    public static Town at(ServerPlayer player) {
        return towns(player.server).at(player.level().dimension(), player.getX(), player.getZ());
    }

    /** Why a charter can't go here, or null if it can. */
    public static Component cannotFound(ServerLevel level, BlockPos pos) {
        Town near = towns(level.getServer()).within(level.dimension(), pos, MIN_DISTANCE);
        if (near != null) {
            return Component.translatable("bobquest.town.too_close", near.name(), MIN_DISTANCE);
        }
        return null;
    }

    /** Cleans up a name typed by a player: no formatting codes, trimmed and cut to {@code max}. Returns "" if nothing is left. */
    public static String clean(String text, int max) {
        StringBuilder out = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (net.minecraft.util.StringUtil.isAllowedChatCharacter(c)) {
                out.append(c);
            }
        }
        String s = out.toString().trim().replaceAll("\\s+", " ");
        return s.length() > max ? s.substring(0, max).trim() : s;
    }

    /** Claims or founds a town with its charter at {@code pos}. Returns null (and tells the player why) if it can't. */
    public static Town found(ServerPlayer player, ServerLevel level, BlockPos pos, String name) {
        Component why = cannotFound(level, pos);
        if (why != null) {
            player.displayClientMessage(why.copy().withStyle(ChatFormatting.RED), false);
            return null;
        }
        String clean = clean(name, Town.MAX_NAME);
        if (clean.isEmpty()) {
            clean = Component.translatable("bobquest.town.default_name", player.getGameProfile().getName()).getString();
        }
        StructureStart start = level.structureManager().getStructureWithPieceAt(pos, (Holder<Structure> h) -> h.is(CLAIMABLE));
        ResourceLocation claimed = start.isValid()
                ? level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(start.getStructure())
                : null;
        Town town = towns(level.getServer()).add(clean, player.getUUID(), player.getGameProfile().getName(),
                level.dimension(), pos, claimed);
        Component message = Component.translatable(claimed != null ? "bobquest.town.claimed" : "bobquest.town.founded",
                player.getDisplayName(), Component.literal(town.name).withStyle(ChatFormatting.GOLD));
        level.getServer().getPlayerList().broadcastSystemMessage(message, false);
        level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.0f, 1.0f);
        TownUpkeep.refreshNicknames(level.getServer());
        return town;
    }

    public static boolean canManage(ServerPlayer player, Town town) {
        return player.getUUID().equals(town.founder) || player.hasPermissions(2);
    }

    public static boolean rename(ServerPlayer player, Town town, String name) {
        String clean = clean(name, Town.MAX_NAME);
        if (!canManage(player, town) || clean.isEmpty() || clean.equals(town.name)) {
            return false;
        }
        Component old = Component.literal(town.name);
        town.name = clean;
        towns(player.server).setDirty();
        player.server.getPlayerList().broadcastSystemMessage(Component.translatable("bobquest.town.renamed",
                old, Component.literal(clean).withStyle(ChatFormatting.GOLD)), false);
        return true;
    }

    /** Whether everything the next level asks for is in. False at the top level. */
    public static boolean projectDone(Town town) {
        TownLevel next = town.tier().next();
        if (next == null) {
            return false;
        }
        for (int i = 0; i < next.needs().size(); i++) {
            if (town.delivered(i) < next.needs().get(i).count()) {
                return false;
            }
        }
        return town.coinsDelivered >= next.coins();
    }

    /**
     * Hands over whatever the player carries that the next level still needs, items and coins.
     * Levels the town up when the project is complete. Returns how many items and copper were taken.
     */
    public static int deliver(ServerPlayer player, Town town) {
        TownLevel next = town.tier().next();
        if (next == null) {
            return 0;
        }
        Inventory inventory = player.getInventory();
        int taken = 0;
        for (int i = 0; i < next.needs().size(); i++) {
            TownLevel.Need need = next.needs().get(i);
            int missing = need.count() - town.delivered(i);
            for (int slot = 0; slot < inventory.getContainerSize() && missing > 0; slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (!stack.isEmpty() && need.ingredient().test(stack)) {
                    int n = Math.min(missing, stack.getCount());
                    stack.shrink(n);
                    missing -= n;
                    town.delivered[i] += n;
                    taken += n;
                }
            }
        }
        int coinsMissing = next.coins() - town.coinsDelivered;
        int coins = Math.min(coinsMissing, Coins.total(player));
        if (coins > 0 && Coins.take(player, coins)) {
            town.coinsDelivered += coins;
            taken += coins;
        }
        if (taken > 0) {
            inventory.setChanged();
            towns(player.server).setDirty();
            player.level().playSound(null, town.charter, SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.BLOCKS, 1.0f, 1.0f);
        }
        if (projectDone(town)) {
            levelUp(player.server, town);
        }
        return taken;
    }

    /** Raises the town a level, clears the project and tells everyone. Also used by the operator command. */
    public static void levelUp(MinecraftServer server, Town town) {
        if (town.level >= TownLevel.max()) {
            return;
        }
        setLevel(server, town, town.level + 1);
        server.getPlayerList().broadcastSystemMessage(Component.translatable("bobquest.town.level_up",
                Component.literal(town.name).withStyle(ChatFormatting.GOLD), town.level,
                Component.translatable("bobquest.town.unlock." + town.level)), false);
        ServerLevel level = server.getLevel(town.dimension);
        if (level != null) {
            BlockPos p = town.charter;
            level.playSound(null, p, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1.0f, 0.8f);
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX() + 0.5, p.getY() + 1.5, p.getZ() + 0.5, 60, 0.5, 0.8, 0.5, 0.4);
        }
    }

    public static void setLevel(MinecraftServer server, Town town, int level) {
        town.level = TownLevel.of(level).number();
        town.delivered = new int[3];
        town.coinsDelivered = 0;
        towns(server).setDirty();
    }

    /**
     * The founder gives a player a nickname shown while that player is in the town; an empty one
     * takes it away.
     */
    public static boolean setNickname(ServerPlayer founder, Town town, UUID target, String targetName, String nickname) {
        if (!canManage(founder, town)) {
            return false;
        }
        String clean = clean(nickname, Town.MAX_NICKNAME);
        if (clean.isEmpty()) {
            if (town.nicknames.remove(target) == null) {
                return false;
            }
            town.nicknamed.remove(target);
        } else {
            town.nicknames.put(target, clean);
            town.nicknamed.put(target, targetName);
        }
        towns(founder.server).setDirty();
        TownUpkeep.refreshNicknames(founder.server);
        return true;
    }

    /** Waypoint travel from one level-4 town's charter to another's. */
    public static boolean travel(ServerPlayer player, Town from, Town to) {
        if (from == to || !from.has(TownLevel.WAYPOINT) || !to.has(TownLevel.WAYPOINT)) {
            return false;
        }
        ServerLevel level = player.server.getLevel(to.dimension);
        if (level == null) {
            return false;
        }
        BlockPos spot = standingSpot(level, to.charter);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.0f);
        player.teleportTo(level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, player.getYRot(), player.getXRot());
        level.playSound(null, spot, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.0f);
        player.displayClientMessage(Component.translatable("bobquest.town.arrived", Component.literal(to.name).withStyle(ChatFormatting.GOLD)), true);
        return true;
    }

    /** A spot next to the charter with room to stand, or the top of the charter if there is none. */
    static BlockPos standingSpot(ServerLevel level, BlockPos charter) {
        level.getChunk(charter);
        for (int r = 1; r <= 3; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    for (int dy = 1; dy >= -2; dy--) {
                        BlockPos feet = charter.offset(dx, dy, dz);
                        if (level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)
                                && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                                && level.getFluidState(feet).isEmpty()) {
                            return feet;
                        }
                    }
                }
            }
        }
        return charter.above();
    }

    /** The charter was taken down: the town is gone and its chest spills out. */
    public static void disband(ServerLevel level, Town town) {
        Towns towns = towns(level.getServer());
        if (towns.byId(town.id) == null) {
            return;
        }
        towns.remove(town);
        Containers.dropContents(level, town.charter, town.chest);
        level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("bobquest.town.disbanded",
                Component.literal(town.name).withStyle(ChatFormatting.GOLD)), false);
        TownUpkeep.refreshNicknames(level.getServer());
    }

    /** Whether a mod payload can be sent to this player (GameTest mock players can't take them). */
    public static boolean canSend(ServerPlayer player) {
        return player.connection != null && player.connection.hasChannel(NicknamePayload.TYPE);
    }
}
