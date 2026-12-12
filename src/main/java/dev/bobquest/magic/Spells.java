package dev.bobquest.magic;

import dev.bobquest.Bobquest;
import dev.bobquest.party.PartyService;
import io.redspace.ironsspellbooks.IronsSpellbooks;
import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * What Bobquest needs to know about spells from Iron's Spells 'n Spellbooks, and the rule that party members'
 * harmful spells pass each other by. The mixins on Iron's classes ({@code mixin/magic}) keep spells from aiming at,
 * pushing or cursing a party member; {@link #onIncomingDamage} stops the few that hurt without asking first.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class Spells {
    private Spells() {
    }

    /**
     * Whether damage comes from a spell. Many spells name the caster as what hit the target, like a sword blow, so
     * anything about weapons has to ask this first.
     */
    public static boolean isSpell(DamageSource source) {
        return source.typeHolder().unwrapKey().filter(key -> key.location().getNamespace().equals(IronsSpellbooks.MODID)).isPresent();
    }

    /** Whether these are two different players in one party. A summoned creature counts as whoever summoned it. */
    public static boolean inOneParty(Entity a, Entity b) {
        return summonerOr(a) instanceof ServerPlayer one && summonerOr(b) instanceof ServerPlayer other
                && PartyService.sameParty(one, other);
    }

    private static Entity summonerOr(Entity entity) {
        return entity instanceof IMagicSummon summon && summon.getSummoner() != null ? summon.getSummoner() : entity;
    }

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (isSpell(event.getSource()) && inOneParty(event.getSource().getEntity(), event.getEntity())) {
            event.setCanceled(true);
        }
    }
}
