package dev.bobquest.bounty;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.discovery.Place;
import dev.bobquest.economy.Coins;
import dev.bobquest.history.BobquestEvent;
import dev.bobquest.magic.Spells;
import dev.bobquest.network.BountyStatePayload;
import dev.bobquest.party.PartyEvents;
import dev.bobquest.party.PartyService;
import dev.bobquest.region.Region;
import dev.bobquest.region.Regions;
import dev.bobquest.registry.ModAttachments;
import dev.bobquest.registry.ModBlocks;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillEvents;
import dev.bobquest.skill.SkillService;
import dev.bobquest.town.TownService;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The jobs on bounty boards. A region's jobs are made from the world's seed and the day, so nothing
 * is saved for boards: every board in a region shows the same ones, and anyone can take them all.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class Bounties {
    /** Jobs a player can be on at once. */
    public static final int MAX_ACTIVE = 3;
    /** Kill jobs a region offers each day, and as many hand-in jobs. */
    static final int OF_EACH = 2;
    public static final long DAY_TICKS = 24000;

    private Bounties() {
    }

    // ---- The jobs on offer ----

    /** World days passed, going by the clock that sleeping and {@code /time set} don't change. */
    public static long today(ServerLevel level) {
        return level.getGameTime() / DAY_TICKS;
    }

    /** What boards at this spot offer on a day: kill jobs, hand-in jobs and, if there's one near, a place to clear. */
    public static List<BountyJob> offers(ServerLevel level, BlockPos pos, long day) {
        Region region = Regions.at(level, pos);
        int x = region == null ? 0 : region.cellX();
        int z = region == null ? 0 : region.cellZ();
        int danger = region == null ? 1 : region.danger();
        String dimension = level.dimension().location().toString();
        long seed = level.getSeed() ^ dimension.hashCode();
        for (long part : new long[] {x, z, day}) {
            seed = RandomSupport.mixStafford13(seed + part);
        }
        RandomSource random = RandomSource.create(seed);
        List<BountyKind> kinds = new ArrayList<>(Arrays.stream(BountyKind.values()).filter(k -> k != BountyKind.PLACE && k.minDanger <= danger).toList());
        Util.shuffle(kinds, random);
        List<BountyJob> jobs = new ArrayList<>();
        for (boolean kill : new boolean[] {true, false}) {
            for (BountyKind kind : kinds.stream().filter(k -> k.kill() == kill).limit(OF_EACH).toList()) {
                jobs.add(job(day + "/" + dimension + "/" + x + "," + z + "/" + jobs.size(), kind, danger, random));
            }
        }
        Place place = region == null ? null : BountyPlaces.of(level, region, day, random);
        if (place != null) {
            jobs.add(placeJob(level, day, place));
        }
        return jobs;
    }

    /** The job to clear a place. Regions next to each other may name the same one, and then it's the same job. */
    private static BountyJob placeJob(ServerLevel level, long day, Place place) {
        int danger = Regions.danger(level, place.approximatePos());
        String id = day + "/" + place.dimension().location() + "/" + place.structure() + "/" + place.startChunk();
        return new BountyJob(id, BountyKind.PLACE, 1, BountyKind.PLACE.pay * danger, danger, Optional.of(place));
    }

    /** More danger pays better: kill jobs because the mobs have to die there, hand-in jobs because they ask for more. */
    private static BountyJob job(String id, BountyKind kind, int danger, RandomSource random) {
        double size = 0.75 + random.nextDouble() * 0.5;
        double more = kind.kill() ? 1.0 : Math.min(4.0, 1.0 + (danger - 1) * 0.5);
        int count = Math.max(1, (int) Math.round(kind.count * size * more));
        double pay = (double) kind.pay * count / kind.count * (kind.kill() ? danger : 1);
        return new BountyJob(id, kind, count, Math.max(1, (int) Math.round(pay)), danger);
    }

    // ---- Taking, handing in and giving up ----

    public static BountyData data(ServerPlayer player) {
        return player.getData(ModAttachments.BOUNTIES);
    }

    /** How many more jobs the player may take now, going by both limits. */
    public static int canTake(ServerPlayer player) {
        BountyData data = data(player);
        int active = data.active().size();
        int today = Config.BOUNTIES_PER_DAY.get() - data.paidOn(today(player.serverLevel())).size() - active;
        return Math.max(0, Math.min(MAX_ACTIVE - active, today));
    }

    /** Takes a job offered by boards at this spot today. False if it isn't, or the player can't take it. */
    public static boolean take(ServerPlayer player, BlockPos board, String id) {
        ServerLevel level = player.serverLevel();
        BountyData data = data(player);
        if (canTake(player) <= 0 || data.paidOn(today(level)).contains(id)) {
            return false;
        }
        for (BountyJob job : offers(level, board, today(level))) {
            if (job.id().equals(id) && !data.isOn(job)) {
                data.add(job);
                level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 1.0f);
                return true;
            }
        }
        return false;
    }

    /** Hands in what the player carries for a job, and pays it out if that finishes it. Returns whether it paid. */
    public static boolean turnIn(ServerPlayer player, String id) {
        BountyData data = data(player);
        BountyData.Active active = data.find(id);
        if (active == null) {
            return false;
        }
        BountyJob job = active.job();
        if (job.kind().handIn()) {
            int given = takeItems(player, job.kind(), job.count() - active.progress());
            active = new BountyData.Active(job, active.progress() + given, active.skill());
            data.update(active);
        }
        if (!active.done()) {
            return false;
        }
        data.remove(id);
        data.recordPaid(today(player.serverLevel()), id);
        Coins.give(player, job.pay());
        Skill skill = job.kind().handIn() ? job.kind().skill() : active.skill().orElse(Skill.DEFENSE);
        if (SkillEvents.earnsXp(player)) {
            SkillService.grant(player, skill, job.xp());
        }
        player.sendSystemMessage(Component.translatable("bobquest.bounty.paid", job.title(), Coins.describe(job.pay()))
                .withStyle(ChatFormatting.GOLD));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.4f);
        return true;
    }

    private static int takeItems(ServerPlayer player, BountyKind kind, int wanted) {
        int left = wanted;
        for (ItemStack stack : player.getInventory().items) {
            if (left > 0 && kind.matches(stack)) {
                int taken = Math.min(left, stack.getCount());
                stack.shrink(taken);
                left -= taken;
            }
        }
        return wanted - left;
    }

    /** Gives up a job. Its progress is lost, but it can be taken again while it's on offer. */
    public static boolean abandon(ServerPlayer player, String id) {
        return data(player).remove(id);
    }

    // ---- Kills ----

    /** Last, so that a death something else prevents doesn't count. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        LivingEntity mob = event.getEntity();
        if (mob.level() instanceof ServerLevel && killer(event.getSource()) instanceof ServerPlayer killer) {
            killed(killer, mob);
        }
    }

    private static Object killer(DamageSource source) {
        return Spells.isFromSummon(source) ? Spells.summonerBehind(source) : source.getEntity();
    }

    /** Counts a kill for the killer and for party members close enough to share its XP. Spawner mobs don't count. */
    private static void killed(ServerPlayer killer, LivingEntity mob) {
        if (SkillEvents.fromSpawner(mob) || Arrays.stream(BountyKind.values()).noneMatch(k -> k.matches(mob))) {
            return;
        }
        int danger = Regions.danger((ServerLevel) mob.level(), mob.blockPosition());
        count(killer, mob, danger);
        PartyService.near(killer, PartyService.NEAR).forEach(member -> count(member, mob, danger));
    }

    private static void count(ServerPlayer player, LivingEntity mob, int danger) {
        if (!SkillEvents.earnsXp(player)) {
            return;
        }
        BountyData data = data(player);
        boolean changed = false;
        for (BountyData.Active before : data.active()) {
            BountyJob job = before.job();
            if (before.done() || danger < job.danger() || !job.kind().matches(mob)) {
                continue;
            }
            advance(player, before);
            changed = true;
        }
        if (changed) {
            sync(player);
        }
    }

    /** One more towards a job that takes fighting, and tells the player. */
    private static void advance(ServerPlayer player, BountyData.Active before) {
        BountyJob job = before.job();
        BountyData.Active now = new BountyData.Active(job, before.progress() + 1, Optional.of(PartyEvents.sharedSkill(player)));
        data(player).update(now);
        if (now.done()) {
            player.sendSystemMessage(Component.translatable("bobquest.bounty.done", job.title()).withStyle(ChatFormatting.GREEN));
            player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 0.8f);
        } else {
            player.displayClientMessage(Component.translatable("bobquest.bounty.progress", job.title(), now.progress(), job.count()), true);
        }
    }

    // ---- Places ----

    /**
     * Finishes the jobs for a place for everyone credited with clearing it. Others who are on one hear that
     * somebody was there first: theirs stays, to be done once the place refills.
     */
    @SubscribeEvent
    static void onPlaceCleared(BobquestEvent.PlaceCleared event) {
        Set<ServerPlayer> players = new LinkedHashSet<>(event.players());
        players.addAll(event.server().getPlayerList().getPlayers());
        for (ServerPlayer player : players) {
            for (BountyData.Active active : data(player).active()) {
                if (active.done() || !active.job().place().equals(Optional.of(event.place()))) {
                    continue;
                }
                if (event.players().contains(player) && SkillEvents.earnsXp(player)) {
                    advance(player, active);
                    sync(player);
                } else {
                    player.sendSystemMessage(Component.translatable("bobquest.bounty.missed", event.place().name()).withStyle(ChatFormatting.YELLOW));
                }
            }
        }
    }

    // ---- Sending ----

    /** Whether the player is at a bounty board there. */
    public static boolean atBoard(ServerPlayer player, BlockPos pos) {
        return player.canInteractWithBlock(pos, 4.0) && player.level().getBlockState(pos).is(ModBlocks.BOUNTY_BOARD.get());
    }

    @SubscribeEvent
    static void onLogIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sync(player);
        }
    }

    /** Sends the player's own jobs, for the journal. */
    public static void sync(ServerPlayer player) {
        if (TownService.canSend(player)) {
            PacketDistributor.sendToPlayer(player, BountyStatePayload.of(player, null, false));
        }
    }

    /** Sends the player's jobs and what the board offers; {@code open} also opens its screen. */
    public static void showBoard(ServerPlayer player, BlockPos board, boolean open) {
        if (TownService.canSend(player)) {
            PacketDistributor.sendToPlayer(player, BountyStatePayload.of(player, board, open));
        }
    }
}
