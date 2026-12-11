package dev.bobquest.client;

import dev.bobquest.Bobquest;
import dev.bobquest.alchemy.Alchemy;
import dev.bobquest.alchemy.IngredientEffect;
import dev.bobquest.perk.PerkList;
import dev.bobquest.skill.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Ingredient tooltips: the effect once learned, otherwise a hint (and with Keen Palate, its kind). */
@EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT)
public final class ClientAlchemyEvents {
    private ClientAlchemyEvents() {
    }

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        IngredientEffect effect = IngredientEffect.of(event.getItemStack());
        Player player = event.getEntity();
        if (effect == null || player == null) {
            return;
        }
        ChatFormatting color = switch (effect.category()) {
            case BENEFICIAL -> ChatFormatting.BLUE;
            case HARMFUL -> ChatFormatting.RED;
            case NEUTRAL -> ChatFormatting.GRAY;
        };
        if (Alchemy.data(player).knows(event.getItemStack().getItem())) {
            event.getToolTip().add(Component.translatable("bobquest.alchemy.tooltip.known",
                    effect.effect().value().getDisplayName()).withStyle(color));
        } else if (SkillService.hasPerk(player, PerkList.ALCHEMY_KEEN_PALATE)) {
            String kind = effect.category() == MobEffectCategory.BENEFICIAL ? "helpful"
                    : effect.category() == MobEffectCategory.HARMFUL ? "harmful" : "neutral";
            event.getToolTip().add(Component.translatable("bobquest.alchemy.tooltip.sensed",
                    Component.translatable("bobquest.alchemy.kind." + kind)).withStyle(color));
        } else {
            event.getToolTip().add(Component.translatable("bobquest.alchemy.tooltip.unknown").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
