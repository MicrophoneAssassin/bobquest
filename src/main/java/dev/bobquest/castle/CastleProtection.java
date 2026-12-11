package dev.bobquest.castle;

import dev.bobquest.Bobquest;
import dev.bobquest.town.TownProtection;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.AnvilRepairEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * Nobody changes the castle by hand: on its grounds players can't break or place blocks or use
 * items on them (buckets, flint and steel, armor stands), mobs can't grief, explosions break
 * nothing and fire goes out ({@code mixin/FireBlockMixin}). Doors, chests and stations still work.
 * Operators in creative are let through. Once the squatters are cleared out, monsters stop
 * spawning there by themselves.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class CastleProtection {
    private CastleProtection() {
    }

    /** Whether this player may not change blocks at a spot. */
    public static boolean blocks(Player player, BlockPos pos) {
        return player instanceof ServerPlayer sp && Castle.at(sp.level(), pos) != null
                && !(sp.gameMode.getGameModeForPlayer() == GameType.CREATIVE && sp.hasPermissions(2));
    }

    private static void refuse(Player player) {
        player.displayClientMessage(Component.translatable("bobquest.castle.protected").withStyle(ChatFormatting.RED), true);
    }

    @SubscribeEvent
    static void onBreak(BlockEvent.BreakEvent event) {
        if (blocks(event.getPlayer(), event.getPos())) {
            refuse(event.getPlayer());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player player) {
            if (blocks(player, event.getPos())) {
                refuse(player);
                event.setCanceled(true);
            }
        } else if (event.getEntity() != null && Castle.at(event.getEntity().level(), event.getPos()) != null) {
            event.setCanceled(true);
        }
    }

    /** The block still reacts (a door opens), but the held item isn't used on it. */
    @SubscribeEvent
    static void onUseOnBlock(PlayerInteractEvent.RightClickBlock event) {
        // A hand snuffs candles out, and nobody could light them again.
        if (event.getLevel().getBlockState(event.getPos()).getBlock() instanceof AbstractCandleBlock && blocks(event.getEntity(), event.getPos())) {
            event.setUseBlock(TriState.FALSE);
        }
        if (!event.getItemStack().isEmpty() && blocks(event.getEntity(), event.getPos())) {
            event.setUseItem(TriState.FALSE);
            BlockState clicked = event.getLevel().getBlockState(event.getPos());
            if (event.getItemStack().getItem() instanceof BlockItem && clicked.getMenuProvider(event.getLevel(), event.getPos()) == null
                    && clicked.isCollisionShapeFullBlock(event.getLevel(), event.getPos())) {
                refuse(event.getEntity());
            }
            resend(event.getEntity());
        }
    }

    @SubscribeEvent
    static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getItemStack().getItem() instanceof BucketItem && blocks(event.getEntity(), event.getPos())) {
            refuse(event.getEntity());
            resend(event.getEntity());
            event.setCanceled(true);
        }
    }

    /** The client may have guessed that an item was used up; show it what it really holds. */
    private static void resend(Player player) {
        player.inventoryMenu.sendAllDataToRemote();
    }

    /** The forge's anvil never wears out: nobody could replace it. */
    @SubscribeEvent
    static void onAnvil(AnvilRepairEvent event) {
        if (Castle.at(event.getEntity().level(), event.getEntity().blockPosition()) != null) {
            event.setBreakChance(0);
        }
    }

    @SubscribeEvent
    static void onMobGriefing(EntityMobGriefingEvent event) {
        Entity entity = event.getEntity();
        if (entity != null && !(entity instanceof Player) && Castle.at(entity.level(), entity.blockPosition()) != null) {
            event.setCanGrief(false);
        }
    }

    @SubscribeEvent
    static void onMobDestroyBlock(LivingDestroyBlockEvent event) {
        if (!(event.getEntity() instanceof Player) && Castle.at(event.getEntity().level(), event.getPos()) != null) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onExplosion(ExplosionEvent.Detonate event) {
        Level level = event.getLevel();
        event.getAffectedBlocks().removeIf(pos -> Castle.at(level, pos) != null);
    }

    @SubscribeEvent
    static void onSpawnCheck(MobSpawnEvent.PositionCheck event) {
        if (event.getEntity().getType().getCategory() == MobCategory.MONSTER && TownProtection.blockedSpawn(event.getSpawnType())
                && event.getLevel() instanceof ServerLevel level) {
            Castle castle = Castle.at(level, BlockPos.containing(event.getX(), event.getY(), event.getZ()));
            if (castle != null && castle.stage(CastleWing.GATEHOUSE) >= CastleWing.CLEARED) {
                event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
            }
        }
    }
}
