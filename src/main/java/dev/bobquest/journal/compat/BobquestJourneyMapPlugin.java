package dev.bobquest.journal.compat;

import dev.bobquest.Bobquest;
import dev.bobquest.network.JournalStatePayload;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.client.JourneyMapPlugin;

/** Found by JourneyMap when it is installed (it scans for the annotation); never loaded otherwise. */
@JourneyMapPlugin(apiVersion = IClientAPI.API_VERSION)
public class BobquestJourneyMapPlugin implements IClientPlugin {
    @Override
    public String getModId() {
        return Bobquest.MODID;
    }

    @Override
    public void initialize(IClientAPI api) {
        JourneyMapMarkers.api = api;
        JourneyMapMarkers.refresh(JournalStatePayload.latest);
    }
}
