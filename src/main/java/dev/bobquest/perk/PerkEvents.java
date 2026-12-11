package dev.bobquest.perk;

import dev.bobquest.Bobquest;
import dev.bobquest.skill.SkillService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Hooks perk effects into the game. Break-time effects are called from SkillEvents.onBreak. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class PerkEvents {
    static final float SPELUNKER_FALL_FACTOR = 0.5f;

    private PerkEvents() {
    }

    /** Fires on both sides: the client predicts mining speed, so it needs the same answer. */
    @SubscribeEvent
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        BlockState state = event.getState();
        float speed = event.getNewSpeed();
        speed = MiningPerks.breakSpeed(player, state, speed);
        speed = WoodcuttingPerks.breakSpeed(player, state, speed);
        event.setNewSpeed(speed);
    }

    @SubscribeEvent
    static void onDrops(BlockDropsEvent event) {
        ServerLevel level = event.getLevel();
        if (!PerkSupport.consumeNatural(level, event.getPos())) {
            return;
        }
        if (event.getBreaker() instanceof ServerPlayer player) {
            MiningPerks.onDrops(player, level, event.getPos(), event.getState(), event.getDrops());
            WoodcuttingPerks.onDrops(player, level, event.getPos(), event.getState(), event.getDrops());
            FarmingPerks.onDrops(player, level, event.getPos(), event.getState(), event.getDrops());
            AlchemyPerks.onDrops(player, level, event.getPos(), event.getState(), event.getDrops());
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        PerkSupport.endOfTick();
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MiningPerks.tickSpelunker(player);
        }
    }

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSource().is(DamageTypeTags.IS_FALL)
                && SkillService.hasPerk(player, PerkList.MINING_SPELUNKER)) {
            event.setAmount(event.getAmount() * SPELUNKER_FALL_FACTOR);
        }
    }

    @SubscribeEvent
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (WoodcuttingPerks.tryArborist(event.getEntity(), event.getLevel(), event.getPos(), state)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
}
