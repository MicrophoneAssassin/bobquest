package dev.bobquest.test;

import dev.bobquest.Bobquest;
import dev.bobquest.party.Companions;
import dev.bobquest.party.PartyService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer. Wolves stand in for hired companions: both are tamed animals with an owner.
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class CompanionTests {
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);

    @GameTest(template = "empty")
    public static void companionsSpareTheParty(GameTestHelper helper) {
        ServerPlayer owner = MockPlayers.join(helper);
        ServerPlayer friend = MockPlayers.join(helper);
        ServerPlayer stranger = MockPlayers.join(helper);
        PartyService.invite(owner, friend);
        PartyService.accept(friend, owner.getUUID());
        Wolf wolf = wolf(helper, owner);
        Wolf friends = wolf(helper, friend);
        Wolf strangers = wolf(helper, stranger);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, SPOT);

        helper.assertTrue(Companions.spares(wolf, owner), "its owner");
        helper.assertTrue(Companions.spares(wolf, friend), "a party member");
        helper.assertFalse(Companions.spares(wolf, stranger), "not someone outside the party");
        helper.assertFalse(Companions.spares(friend, owner), "players decide for themselves");

        wolf.setTarget(friends);
        helper.assertTrue(wolf.getTarget() == null, "won't go after a party member's companion");
        wolf.setTarget(zombie);
        helper.assertTrue(wolf.getTarget() == zombie, "still fights monsters");

        helper.assertFalse(friends.hurt(helper.getLevel().damageSources().mobAttack(wolf), 2f), "no damage to a friend's companion");
        helper.assertTrue(strangers.hurt(helper.getLevel().damageSources().mobAttack(wolf), 2f), "a stranger's can be hurt");
        PartyService.leave(friend);
        PartyService.leave(owner);
        helper.succeed();
    }

    static Wolf wolf(GameTestHelper helper, ServerPlayer owner) {
        Wolf wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, SPOT);
        wolf.tame(owner);
        return wolf;
    }
}
