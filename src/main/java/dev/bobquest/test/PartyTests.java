package dev.bobquest.test;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.party.Parties;
import dev.bobquest.party.Parties.Party;
import dev.bobquest.party.PartyBuffs;
import dev.bobquest.party.PartyCompass;
import dev.bobquest.party.PartyRole;
import dev.bobquest.party.PartyService;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class PartyTests {
    private static final BlockPos SPOT = new BlockPos(2, 1, 2);

    // ---- Forming and leaving ----

    @GameTest(template = "empty")
    public static void acceptingAnInviteStartsAParty(GameTestHelper helper) {
        ServerPlayer host = player(helper);
        ServerPlayer guest = player(helper);
        helper.assertFalse(PartyService.accept(guest, host.getUUID()), "no invite yet");
        PartyService.invite(host, guest);
        helper.assertTrue(PartyService.accept(guest, host.getUUID()), "accepted");
        Party party = PartyService.party(host);
        helper.assertTrue(party != null && party.has(guest.getUUID()), "both in one party");
        helper.assertValueEqual(party.leader(), host.getUUID(), "the inviter leads");
        helper.assertFalse(PartyService.accept(guest, host.getUUID()), "an invite works once");
        PartyService.leave(guest);
        helper.assertTrue(PartyService.party(host) == null, "a party of one disbands");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void leaderLeavingPassesTheLead(GameTestHelper helper) {
        ServerPlayer a = player(helper);
        ServerPlayer b = player(helper);
        ServerPlayer c = player(helper);
        party(a, b, c);
        PartyService.leave(a);
        Party party = PartyService.party(b);
        helper.assertValueEqual(party.leader(), b.getUUID(), "next to join leads");
        helper.assertTrue(party.has(c.getUUID()) && !party.has(a.getUUID()), "members");
        disband(b, c);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void onlyTheLeaderCanKick(GameTestHelper helper) {
        ServerPlayer a = player(helper);
        ServerPlayer b = player(helper);
        ServerPlayer c = player(helper);
        party(a, b, c);
        helper.assertFalse(PartyService.kick(b, c.getUUID()), "a member can't kick");
        helper.assertTrue(PartyService.kick(a, c.getUUID()), "the leader can");
        helper.assertTrue(PartyService.party(c) == null, "kicked");
        disband(a, b);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void joiningAnotherPartyLeavesTheOld(GameTestHelper helper) {
        ServerPlayer a = player(helper);
        ServerPlayer b = player(helper);
        ServerPlayer c = player(helper);
        ServerPlayer d = player(helper);
        party(a, b, c);
        PartyService.invite(d, c);
        PartyService.accept(c, d.getUUID());
        helper.assertTrue(PartyService.sameParty(c, d), "c joined d");
        helper.assertFalse(PartyService.sameParty(a, c), "and left a's party");
        helper.assertTrue(PartyService.sameParty(a, b), "a and b stay together");
        disband(a, b, c, d);
        helper.succeed();
    }

    // ---- The shared party ----

    @GameTest(template = "empty")
    public static void loggingInJoinsTheSharedParty(GameTestHelper helper) {
        ServerPlayer a = player(helper);
        ServerPlayer b = player(helper);
        ServerPlayer c = player(helper);
        helper.assertTrue(PartyService.autoJoin(a), "a joins");
        helper.assertTrue(PartyService.party(a) != null, "even alone");
        helper.assertTrue(PartyService.autoJoin(b), "b joins");
        helper.assertTrue(PartyService.sameParty(a, b), "the same party");
        helper.assertFalse(PartyService.autoJoin(b), "already in it");

        PartyService.leave(b);
        helper.assertTrue(PartyService.party(a) != null, "the shared party stays with one member");
        helper.assertFalse(PartyService.autoJoin(b), "who left stays out");
        party(a, b);
        helper.assertTrue(PartyService.sameParty(a, b), "until they accept an invite");

        party(c, b);
        helper.assertFalse(PartyService.autoJoin(b), "another party is kept");
        disband(a, b, c);
        helper.assertTrue(PartyService.party(a) == null, "gone once everyone left");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sharedPartyOfOneSurvivesARestart(GameTestHelper helper) {
        ServerPlayer a = player(helper);
        PartyService.autoJoin(a);
        var registries = helper.getLevel().registryAccess();
        Parties saved = PartyService.parties(a.server);
        Parties loaded = Parties.load(saved.save(new CompoundTag(), registries), registries);
        helper.assertTrue(loaded.partyOf(a.getUUID()) != null, "still in the party");
        helper.assertValueEqual(loaded.partyOf(a.getUUID()).id(), PartyService.party(a).id(), "the same one");
        disband(a);
        helper.succeed();
    }

    // ---- The party compass ----

    @GameTest(template = "empty")
    public static void compassGetsPartyMembersOnly(GameTestHelper helper) {
        ServerPlayer a = player(helper);
        ServerPlayer b = player(helper);
        player(helper);
        helper.assertTrue(PartyCompass.spots(a).isEmpty(), "nobody without a party");
        party(a, b);
        place(helper, b, new Vec3(4.5, 1, 1.5));
        var spots = PartyCompass.spots(a);
        helper.assertValueEqual(spots.size(), 1, "the one other member");
        helper.assertValueEqual(spots.get(0).id(), b.getUUID(), "b");
        helper.assertValueEqual(spots.get(0).pos().pos(), b.blockPosition(), "where b is");
        disband(a, b);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void compassAnglesMatchYaw(GameTestHelper helper) {
        helper.assertValueEqual(PartyCompass.bearing(0, 5) + 0f, 0f, "south");
        helper.assertValueEqual(PartyCompass.bearing(-5, 0), 90f, "west");
        helper.assertValueEqual(PartyCompass.bearing(5, 0), -90f, "east");
        helper.assertValueEqual(PartyCompass.turn(0, 90), 90f, "facing south, west is to the right");
        helper.assertValueEqual(PartyCompass.turn(170, -170), 20f, "the short way round");
        helper.assertValueEqual(PartyCompass.turn(720 + 90, 45), -45f, "yaw can be any number of turns");
        helper.succeed();
    }

    // ---- Shared kill XP ----

    @GameTest(template = "empty")
    public static void partyMembersNearbyShareKillXp(GameTestHelper helper) {
        ServerPlayer killer = player(helper);
        ServerPlayer archer = player(helper);
        ServerPlayer faraway = player(helper);
        ServerPlayer stranger = player(helper);
        party(killer, archer, faraway);
        killer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        archer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        place(helper, killer, new Vec3(1.5, 1, 1.5));
        place(helper, archer, new Vec3(4.5, 1, 1.5));
        place(helper, stranger, new Vec3(3.5, 1, 1.5));
        place(helper, faraway, new Vec3(1.5, 1, 80.5));
        Pig pig = helper.spawn(EntityType.PIG, SPOT);
        pig.hurt(killer.damageSources().playerAttack(killer), 100.0f);
        // A pig's kill bonus is 10 x 2.5; a party member nearby gets half, in the skill of what they hold.
        helper.assertValueEqual(SkillService.data(archer).xp(Skill.ARCHERY), scaled(10 * 2.5 * 0.5), "archer's share");
        helper.assertValueEqual(SkillService.data(faraway).xp(Skill.DEFENSE), 0L, "too far away");
        helper.assertValueEqual(SkillService.data(stranger).xp(Skill.DEFENSE), 0L, "not in the party");
        disband(killer, archer, faraway);
        helper.succeed();
    }

    // ---- Role buffs ----

    @GameTest(template = "empty")
    public static void roleBuffsNeedAParty(GameTestHelper helper) {
        ServerPlayer scout = player(helper);
        ServerPlayer friend = player(helper);
        PartyService.setRole(scout, PartyRole.SCOUT);
        double base = scout.getAttributeValue(Attributes.MOVEMENT_SPEED);
        PartyBuffs.refresh(scout);
        helper.assertValueEqual(scout.getAttributeValue(Attributes.MOVEMENT_SPEED), base, "no buff alone");
        party(scout, friend);
        helper.assertTrue(Math.abs(scout.getAttributeValue(Attributes.MOVEMENT_SPEED) - base * 1.1) < 1e-6, "10% faster in a party");
        helper.assertValueEqual(scout.getAttributeValue(Attributes.SAFE_FALL_DISTANCE), 6.0, "safer falls");
        PartyService.leave(friend);
        helper.assertValueEqual(scout.getAttributeValue(Attributes.MOVEMENT_SPEED), base, "buff gone when the party ends");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void guardianAndProspectorBuffs(GameTestHelper helper) {
        ServerPlayer guardian = player(helper);
        ServerPlayer prospector = player(helper);
        PartyService.setRole(guardian, PartyRole.GUARDIAN);
        PartyService.setRole(prospector, PartyRole.PROSPECTOR);
        party(guardian, prospector);
        helper.assertValueEqual(guardian.getMaxHealth(), 24.0f, "two more hearts");
        helper.assertValueEqual(guardian.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.25, "knockback resistance");
        helper.assertTrue(Math.abs(prospector.getAttributeValue(Attributes.BLOCK_BREAK_SPEED) - 1.15) < 1e-6, "breaks blocks 15% faster");
        helper.assertValueEqual(prospector.getMaxHealth(), 20.0f, "each gets only their own buff");
        PartyService.setRole(guardian, PartyRole.SCOUT);
        helper.assertValueEqual(guardian.getMaxHealth(), 20.0f, "changing role swaps the buff");
        disband(guardian, prospector);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void strikerHitsHarder(GameTestHelper helper) {
        ServerPlayer striker = player(helper);
        ServerPlayer friend = player(helper);
        PartyService.setRole(striker, PartyRole.STRIKER);
        party(striker, friend);
        Pig pig = helper.spawn(EntityType.PIG, SPOT);
        pig.hurt(striker.damageSources().playerAttack(striker), 5.0f);
        helper.assertValueEqual(pig.getHealth(), 10.0f - 5.5f, "10% more damage");
        disband(striker, friend);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void medicHealsPartyMembersNearby(GameTestHelper helper) {
        ServerPlayer medic = player(helper);
        ServerPlayer friend = player(helper);
        ServerPlayer stranger = player(helper);
        PartyService.setRole(medic, PartyRole.MEDIC);
        party(medic, friend);
        place(helper, medic, new Vec3(1.5, 1, 1.5));
        place(helper, friend, new Vec3(5.5, 1, 1.5));
        place(helper, stranger, new Vec3(3.5, 1, 1.5));
        for (ServerPlayer p : new ServerPlayer[] {medic, friend, stranger}) {
            p.setHealth(10.0f);
        }
        PartyBuffs.medicHeal(medic);
        helper.assertValueEqual(medic.getHealth(), 11.0f, "heals themself");
        helper.assertValueEqual(friend.getHealth(), 11.0f, "heals a party member");
        helper.assertValueEqual(stranger.getHealth(), 10.0f, "not someone outside the party");
        disband(medic, friend);
        helper.succeed();
    }

    // ---- Helpers ----

    static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        SkillService.data(player).reset();
        return player;
    }

    /** Puts the players in one party, the first leading. */
    static void party(ServerPlayer leader, ServerPlayer... others) {
        for (ServerPlayer other : others) {
            PartyService.invite(leader, other);
            PartyService.accept(other, leader.getUUID());
        }
    }

    /** Takes the players out of their parties, so the saved test world doesn't collect them. */
    static void disband(ServerPlayer... players) {
        for (ServerPlayer player : players) {
            if (PartyService.party(player) != null) {
                PartyService.leave(player);
            }
        }
    }

    private static void place(GameTestHelper helper, ServerPlayer player, Vec3 relative) {
        Vec3 pos = helper.absoluteVec(relative);
        player.moveTo(pos.x, pos.y, pos.z);
    }

    private static long scaled(double baseXp) {
        return Math.round(baseXp * Config.SKILL_XP_MULTIPLIER.get());
    }
}
