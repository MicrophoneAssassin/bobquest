package dev.bobquest.encounter;

import java.util.HashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;

import dev.bobquest.Bobquest;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/** Every {@link Encounter} in the data packs, by its own id and by the structures it guards. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class Encounters extends SimpleJsonResourceReloadListener {
    private static volatile Map<ResourceLocation, Encounter> byId = Map.of();
    private static volatile Map<ResourceLocation, ResourceLocation> byStructure = Map.of();

    private Encounters() {
        super(new Gson(), "encounter");
    }

    @SubscribeEvent
    static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new Encounters());
    }

    public static Map<ResourceLocation, Encounter> all() {
        return byId;
    }

    public static Encounter get(ResourceLocation id) {
        return byId.get(id);
    }

    /** The id of the encounter that guards this kind of structure, or null. */
    public static ResourceLocation guarding(ResourceLocation structure) {
        return byStructure.get(structure);
    }

    /** For GameTests: guards a structure until the next reload, or with a null encounter stops guarding it. */
    public static void attach(ResourceLocation structure, ResourceLocation encounter) {
        Map<ResourceLocation, ResourceLocation> structures = new HashMap<>(byStructure);
        if (encounter == null) {
            structures.remove(structure);
        } else {
            structures.put(structure, encounter);
        }
        byStructure = Map.copyOf(structures);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resources, ProfilerFiller profiler) {
        Map<ResourceLocation, Encounter> encounters = new HashMap<>();
        Map<ResourceLocation, ResourceLocation> structures = new HashMap<>();
        files.forEach((id, json) -> Encounter.CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(error -> Bobquest.LOGGER.error("Couldn't read encounter {}: {}", id, error))
                .ifPresent(encounter -> {
                    encounters.put(id, encounter);
                    encounter.structures().forEach(structure -> structures.put(structure, id));
                }));
        byId = Map.copyOf(encounters);
        byStructure = Map.copyOf(structures);
    }
}
