package dev.bobquest.test;

import java.util.List;
import java.util.Objects;

import de.markusbordihn.easynpc.data.dialog.DialogButtonEntry;
import de.markusbordihn.easynpc.data.dialog.DialogDataEntry;
import de.markusbordihn.easynpc.entity.easynpc.EasyNPC;
import de.markusbordihn.easynpc.menu.dialog.DialogMenu;
import de.markusbordihn.easynpc.network.message.client.OpenMenuCallbackMessage;
import de.markusbordihn.easynpc.network.message.server.ExecuteDialogButtonActionMessage;
import de.markusbordihn.easynpc.network.message.server.OpenMenuMessage;
import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Place;
import dev.bobquest.town.Town;
import dev.bobquest.town.TownService;
import dev.bobquest.town.Towns;
import dev.bobquest.townspeople.Rumors;
import dev.bobquest.townspeople.TownJob;
import dev.bobquest.townspeople.Townspeople;
import dev.bobquest.townspeople.Townsperson;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Townspeople. Each test has its own batch, for the same reason as {@link ClaimTests}. */
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class TownspeopleTests {
    private static final BlockPos SPOT = new BlockPos(4, 1, 4);

    private static Town townWithInnkeeper(GameTestHelper helper, ServerPlayer founder) {
        MinecraftServer server = helper.getLevel().getServer();
        Town town = ClaimTests.found(helper, founder, helper.absolutePos(SPOT));
        Townspeople.keep(server, town);
        helper.assertTrue(town.people().isEmpty(), "nobody comes at level 1");
        TownService.setLevel(server, town, 2);
        Townspeople.keep(server, town);
        helper.assertTrue(town.person(TownJob.INNKEEPER) != null, "the innkeeper comes at level 2");
        return town;
    }

    private static Entity entity(GameTestHelper helper, Town town) {
        return helper.getLevel().getEntity(town.person(TownJob.INNKEEPER).id());
    }

    /** Easy NPC asks the client before it opens a menu; answers for a stand-in player, who has no client. */
    private static void answerMenuRequest(GameTestHelper helper, ServerPlayer player) {
        EmbeddedChannel channel = (EmbeddedChannel) player.connection.getConnection().channel();
        OpenMenuCallbackMessage request = channel.outboundMessages().stream()
                .map(message -> message instanceof ClientboundCustomPayloadPacket packet && packet.payload() instanceof OpenMenuCallbackMessage m ? m : null)
                .filter(Objects::nonNull).findFirst().orElse(null);
        helper.assertTrue(request != null, "the innkeeper offers to talk");
        new OpenMenuMessage(request.uuid(), request.menuId()).handleServer(player);
    }

    private static boolean wasTold(ServerPlayer player, String key) {
        EmbeddedChannel channel = (EmbeddedChannel) player.connection.getConnection().channel();
        return channel.outboundMessages().stream().anyMatch(message -> message instanceof ClientboundSystemChatPacket chat
                && chat.content().getContents() instanceof TranslatableContents text && text.getKey().equals(key));
    }

    /** Two players talk to the innkeeper at once, and each gets their own answer from the same button. */
    @GameTest(template = "empty_large", batch = "people_talk")
    public static void innkeeperAnswersTwoPlayersAtOnce(GameTestHelper helper) {
        ServerPlayer one = ClaimTests.player(helper);
        ServerPlayer two = ClaimTests.player(helper);
        Town town = townWithInnkeeper(helper, one);
        Entity innkeeper = entity(helper, town);
        helper.assertTrue(innkeeper instanceof EasyNPC<?>, "the innkeeper is in the world");
        Place place = new Place(helper.getLevel().dimension(), Bobquest.id("old_mill"), new ChunkPos(town.charter()).toLong());
        Rumors.set(town, one, place);
        for (ServerPlayer player : List.of(one, two)) {
            player.moveTo(innkeeper.getX() + 1, innkeeper.getY(), innkeeper.getZ());
            player.interactOn(innkeeper, InteractionHand.MAIN_HAND);
        }
        helper.runAfterDelay(5, () -> {
            DialogDataEntry dialog = ((EasyNPC<?>) innkeeper).getEasyNPCDialogData().getDialogDataSet().getDialog("default");
            DialogButtonEntry ask = dialog.getDialogButtons().stream().filter(b -> b.label().equals("places")).findFirst().orElseThrow();
            answerMenuRequest(helper, one);
            answerMenuRequest(helper, two);
            for (ServerPlayer player : List.of(one, two)) {
                helper.assertTrue(player.containerMenu instanceof DialogMenu, "the dialogue is open for both at the same time");
            }
            for (ServerPlayer player : List.of(one, two)) {
                new ExecuteDialogButtonActionMessage(innkeeper.getUUID(), dialog.getId(), ask.id()).handleServer(player);
            }
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(wasTold(one, "bobquest.townsperson.places.one"), "the first hears of the place");
                helper.assertTrue(wasTold(two, "bobquest.townsperson.places.none"), "the second has no place to hear of");
                ClaimTests.done(helper);
            });
        });
    }

    /** They can't be hurt, come back when removed anyway, and leave with the town. */
    @GameTest(template = "empty_large", batch = "people_stay")
    public static void innkeeperStaysAsLongAsTheTown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = ClaimTests.player(helper);
        Town town = townWithInnkeeper(helper, player);
        Townsperson person = town.person(TownJob.INNKEEPER);
        Entity first = entity(helper, town);
        helper.assertFalse(first.hurt(level.damageSources().playerAttack(player), 100f), "players can't hurt them");
        helper.assertFalse(first.hurt(level.damageSources().lava(), 100f), "lava can't hurt them");
        first.discard();
        helper.runAfterDelay(2, () -> {
            Townspeople.keep(level.getServer(), town);
            Entity second = entity(helper, town);
            helper.assertTrue(second != null && second != first, "someone missing is put back");
            helper.assertValueEqual(town.person(TownJob.INNKEEPER), person, "as the same person");
            TownService.disband(level, town);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(level.getEntity(person.id()) == null, "they leave when the charter is taken down");
                ClaimTests.done(helper);
            });
        });
    }

    @GameTest(template = "empty_large", batch = "people_saved")
    public static void townspeopleAreSaved(GameTestHelper helper) {
        Town town = townWithInnkeeper(helper, ClaimTests.player(helper));
        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = TownService.towns(helper.getLevel().getServer()).save(new CompoundTag(), registries);
        Town loaded = Towns.load(saved, registries).byId(town.id());
        helper.assertValueEqual(loaded.people(), town.people(), "the town's people after loading");
        ClaimTests.done(helper);
    }
}
