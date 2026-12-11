package dev.bobquest.client;

import dev.bobquest.Bobquest;
import dev.bobquest.perk.ArcheryPerks;
import dev.bobquest.perk.PerkList;
import dev.bobquest.skill.SkillService;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;

/** Perk effects that only the player's own client can show. */
@EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT)
public final class ClientPerkEvents {
    private ClientPerkEvents() {
    }

    /** Eagle Eye: sneaking while drawing a bow zooms in. */
    @SubscribeEvent
    static void onFov(ComputeFovModifierEvent event) {
        Player player = event.getPlayer();
        if (player.isUsingItem() && player.getUseItem().getItem() instanceof BowItem && player.isCrouching()
                && SkillService.hasPerk(player, PerkList.ARCHERY_EAGLE_EYE)) {
            event.setNewFovModifier(event.getNewFovModifier() * ArcheryPerks.EAGLE_EYE_FOV);
        }
    }
}
