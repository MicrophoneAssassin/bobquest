package dev.bobquest.journal.compat;

import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;

/** Keeps server-side web maps (squaremap) in step with towns and waystones, when one is installed. */
public final class WebMaps {
    private WebMaps() {
    }

    public static void refresh(MinecraftServer server) {
        if (ModList.get() != null && ModList.get().isLoaded("squaremap")) {
            SquaremapLayers.refresh(server);
        }
    }
}
