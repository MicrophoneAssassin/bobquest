package dev.bobquest.client;

import dev.bobquest.Bobquest;
import dev.bobquest.inventory.ContainerSort;
import dev.bobquest.network.SortContainerPayload;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A small Sort button in the top-right corner of chest, barrel and shulker box screens. Left out when
 * Inventory Profiles Next is installed (the modpack has it), which puts its own sort buttons there.
 */
@EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT)
public final class ClientSortButton {
    static final int WIDTH = 26;
    static final int HEIGHT = 11;

    private ClientSortButton() {
    }

    @SubscribeEvent
    static void onInit(ScreenEvent.Init.Post event) {
        if (ModList.get().isLoaded("inventoryprofilesnext")
                || !(event.getScreen() instanceof AbstractContainerScreen<?> screen) || !ContainerSort.sortable(screen.getMenu())) {
            return;
        }
        int containerId = screen.getMenu().containerId;
        int x = screen.getGuiLeft() + screen.getXSize() - 7 - WIDTH;
        int y = screen.getGuiTop() + 4;
        event.addListener(Button.builder(Component.translatable("bobquest.sort"),
                        button -> PacketDistributor.sendToServer(new SortContainerPayload(containerId)))
                .bounds(x, y, WIDTH, HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("bobquest.sort.tooltip")))
                .build());
    }
}
