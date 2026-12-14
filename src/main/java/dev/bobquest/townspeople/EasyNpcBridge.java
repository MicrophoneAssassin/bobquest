package dev.bobquest.townspeople;

import java.util.List;
import java.util.UUID;

import de.markusbordihn.easynpc.api.action.ActionRegistry;
import de.markusbordihn.easynpc.api.action.CustomActionExecutor;
import de.markusbordihn.easynpc.api.handler.EasyNPCEntityHandler;
import de.markusbordihn.easynpc.data.action.ActionDataEntry;
import de.markusbordihn.easynpc.entity.easynpc.EasyNPC;
import dev.bobquest.Bobquest;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** The only class that touches Easy NPC, which is optional: use it only when the mod is there. */
final class EasyNpcBridge {
    private EasyNpcBridge() {
    }

    /** Makes our dialogue buttons work. Presets use them as {@code Type:"CUSTOM",Cmd:"bobquest:<id>"}. */
    static void register() {
        ActionRegistry.register(Bobquest.id("ask_places"), new CustomActionExecutor() {
            @Override
            @SuppressWarnings("deprecation")
            public void execute(ActionDataEntry entry, EasyNPC<?> npc, ServerPlayer player, List<String> arguments) {
                if (player != null) {
                    Rumors.tell(player, npc.getEntityUUID());
                }
            }
        });
    }

    /** Puts a character in the world, or returns null if the preset is missing or broken. */
    static Entity spawn(ServerLevel level, ResourceLocation preset, Vec3 pos, UUID id) {
        return EasyNPCEntityHandler.spawnFromPreset(preset, level, pos, id, null).<Entity>map(EasyNPC::getEntity).orElse(null);
    }

    /** Takes a character away for good, so Easy NPC doesn't keep a copy to bring back. */
    static void remove(ServerLevel level, UUID id) {
        EasyNPCEntityHandler.delete(id, level);
    }
}
