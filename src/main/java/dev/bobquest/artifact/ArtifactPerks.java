package dev.bobquest.artifact;

import dev.bobquest.castle.Castle;
import net.minecraft.server.MinecraftServer;

/** What the artifacts on their pedestals do for every player, wherever they are. Neutral until each is there. */
public final class ArtifactPerks {
    /** Bandit King's Crown: coins from mobs are multiplied by this. */
    public static final double MOB_COINS = 1.5;

    private ArtifactPerks() {
    }

    private static boolean has(MinecraftServer server, Artifact artifact) {
        return server != null && Castle.get(server).has(artifact);
    }

    public static double mobCoins(MinecraftServer server) {
        return has(server, Artifact.BANDIT_KINGS_CROWN) ? MOB_COINS : 1.0;
    }

    /** Gravekeeper's Lantern: shrine blessings outlast death. */
    public static boolean keepsBlessings(MinecraftServer server) {
        return has(server, Artifact.GRAVEKEEPERS_LANTERN);
    }
}
