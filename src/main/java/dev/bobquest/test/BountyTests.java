package dev.bobquest.test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.bounty.Bounties;
import dev.bobquest.bounty.BountyData;
import dev.bobquest.bounty.BountyJob;
import dev.bobquest.bounty.BountyKind;
import dev.bobquest.economy.Coins;
import dev.bobquest.region.Regions;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class BountyTests {
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);

    @GameTest(template = "empty")
    public static void killJobsCountForThePartyAndPayOnce(GameTestHelper helper) {
        ServerPlayer killer = player(helper);
        ServerPlayer friend = player(helper);
        ServerPlayer stranger = player(helper);
        PartyTests.party(killer, friend);
        int danger = Regions.danger(helper.getLevel(), helper.absolutePos(SPOT));
        BountyJob here = new BountyJob("test/here", BountyKind.ZOMBIES, 2, 20, danger);
        BountyJob worse = new BountyJob("test/worse", BountyKind.ZOMBIES, 2, 20, danger + 1);
        for (ServerPlayer player : List.of(killer, friend, stranger)) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            Bounties.data(player).add(here);
            Bounties.data(player).add(worse);
        }
        kill(helper, killer);
        helper.assertFalse(Bounties.turnIn(friend, here.id()), "not done after one");
        kill(helper, killer);
        kill(helper, killer);
        for (ServerPlayer player : List.of(killer, friend)) {
            helper.assertValueEqual(Bounties.data(player).find(here.id()).progress(), 2, "kills counted, none past the goal");
            helper.assertValueEqual(Bounties.data(player).find(worse.id()).progress(), 0, "this place isn't dangerous enough");
        }
        helper.assertValueEqual(Bounties.data(stranger).find(here.id()).progress(), 0, "not in the party");

        int coins = Coins.total(friend);
        long xp = SkillService.data(friend).xp(Skill.BLADES);
        helper.assertTrue(Bounties.turnIn(friend, here.id()), "paid out");
        helper.assertFalse(Bounties.turnIn(friend, here.id()), "only once");
        helper.assertValueEqual(Coins.total(friend) - coins, 20, "pay");
        helper.assertTrue(SkillService.data(friend).xp(Skill.BLADES) > xp, "XP for the weapon they held");
        PartyTests.disband(killer, friend);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void handInJobsTakeWhatIsCarried(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BountyJob job = new BountyJob("test/wheat", BountyKind.WHEAT, 10, 9, 1);
        Bounties.data(player).add(job);
        player.getInventory().add(new ItemStack(Items.WHEAT, 6));
        helper.assertFalse(Bounties.turnIn(player, job.id()), "four short");
        helper.assertValueEqual(player.getInventory().countItem(Items.WHEAT), 0, "handed in");
        player.getInventory().add(new ItemStack(Items.WHEAT, 6));
        helper.assertTrue(Bounties.turnIn(player, job.id()), "finished");
        helper.assertValueEqual(player.getInventory().countItem(Items.WHEAT), 2, "keeps what's left over");
        helper.assertValueEqual(Coins.total(player), 9, "pay");
        helper.assertTrue(SkillService.data(player).xp(Skill.FARMING) > 0, "farming XP");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void jobsHaveLimits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        BlockPos board = helper.absolutePos(SPOT);
        List<BountyJob> offers = Bounties.offers(level, board, Bounties.today(level));
        helper.assertValueEqual(offers, Bounties.offers(level, board.above(), Bounties.today(level)), "the same on every board here");
        Set<BountyKind> kinds = new HashSet<>();
        offers.forEach(job -> kinds.add(job.kind()));
        helper.assertValueEqual(kinds.size(), 4, "four different jobs");

        helper.assertFalse(Bounties.take(player, board, "made/up"), "only jobs on offer");
        for (int i = 0; i < offers.size(); i++) {
            helper.assertValueEqual(Bounties.take(player, board, offers.get(i).id()), i < Bounties.MAX_ACTIVE, "taking job " + (i + 1));
        }
        // Job 3 is a hand-in job.
        BountyJob paid = offers.get(2);
        player.getInventory().add(new ItemStack(paid.kind().icon().getItem(), 64));
        player.getInventory().add(new ItemStack(paid.kind().icon().getItem(), 64));
        helper.assertTrue(Bounties.turnIn(player, paid.id()), "paid out");
        helper.assertFalse(Bounties.take(player, board, paid.id()), "not twice in a day");
        helper.assertValueEqual(Bounties.canTake(player), Math.min(1, Config.BOUNTIES_PER_DAY.get() - 3), "room for one");

        // Saved and loaded again.
        var saved = BountyData.CODEC.encodeStart(NbtOps.INSTANCE, Bounties.data(player)).getOrThrow();
        BountyData loaded = BountyData.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertValueEqual(loaded.active(), Bounties.data(player).active(), "active jobs");
        helper.assertValueEqual(loaded.paidOn(Bounties.today(level)), List.of(paid.id()), "paid today");
        helper.assertTrue(loaded.paidOn(Bounties.today(level) + 1).isEmpty(), "a new day starts over");
        helper.succeed();
    }

    private static void kill(GameTestHelper helper, ServerPlayer killer) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, SPOT);
        zombie.hurt(killer.damageSources().playerAttack(killer), 1000.0f);
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 pos = helper.absoluteVec(new Vec3(1.5, 1, 1.5));
        player.teleportTo(pos.x, pos.y, pos.z);
        return player;
    }
}
