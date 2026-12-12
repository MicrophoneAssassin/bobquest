package dev.bobquest.client;

import dev.bobquest.Bobquest;
import dev.bobquest.gear.Unique;
import dev.bobquest.gear.UniqueArmorItem;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Makes Longwatch look and zoom like a drawn bow, which the game only does for its own bow, and colors worn uniques. */
public final class ClientUniques {
    private ClientUniques() {
    }

    @EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        private Setup() {
        }

        @SubscribeEvent
        static void onSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> {
                Item bow = Unique.LONGWATCH.item();
                ItemProperties.register(bow, ResourceLocation.withDefaultNamespace("pull"), (stack, level, holder, seed) ->
                        holder == null || holder.getUseItem() != stack ? 0.0f
                                : (stack.getUseDuration(holder) - holder.getUseItemRemainingTicks()) / 20.0f);
                ItemProperties.register(bow, ResourceLocation.withDefaultNamespace("pulling"), (stack, level, holder, seed) ->
                        holder != null && holder.isUsingItem() && holder.getUseItem() == stack ? 1.0f : 0.0f);
            });
        }

        @SubscribeEvent
        static void onExtensions(RegisterClientExtensionsEvent event) {
            for (Unique unique : Unique.values()) {
                if (unique.item() instanceof UniqueArmorItem armor) {
                    event.registerItem(new IClientItemExtensions() {
                        @Override
                        public int getDefaultDyeColor(ItemStack stack) {
                            return FastColor.ARGB32.opaque(armor.color);
                        }
                    }, armor);
                }
            }
        }
    }

    @EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT)
    static final class Zoom {
        private Zoom() {
        }

        /** Before Eagle Eye, which zooms further. */
        @SubscribeEvent(priority = EventPriority.HIGH)
        static void onFov(ComputeFovModifierEvent event) {
            Player player = event.getPlayer();
            if (player.isUsingItem() && player.getUseItem().is(Unique.LONGWATCH.item())) {
                float pull = Math.min(1.0f, player.getTicksUsingItem() / 20.0f);
                event.setNewFovModifier(event.getNewFovModifier() * (1.0f - pull * pull * 0.15f));
            }
        }
    }
}
