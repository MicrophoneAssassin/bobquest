package dev.bobquest.magic;

import java.util.List;
import java.util.function.Supplier;

import dev.bobquest.perk.SmithingPerks;
import dev.bobquest.perk.SmithingPerks.Quality;
import dev.bobquest.skill.Skill;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * A wand: right-click casts its one spell, with no spellbook. It costs the spell's normal mana and cooldown, and is
 * weaker than a spellbook unless its quality makes up for it. The spell belongs to the kind of wand and is not stored
 * on the stack, so nobody can swap it at Iron's arcane anvil. What happens during the cast is in {@link Wands}.
 */
public class WandItem extends Item {
    /** How many casts a plain wand lasts. */
    public static final int USES = 250;
    static final int SPELL_LEVEL = 1;

    private final Supplier<AbstractSpell> spell;
    private final Skill skill;

    /** {@code skill} is the one its spell trains, which is also what shared kill XP goes to while it's held. */
    public WandItem(Supplier<AbstractSpell> spell, Skill skill, Properties properties) {
        super(properties.durability(USES));
        this.spell = spell;
        this.skill = skill;
    }

    public AbstractSpell spell() {
        return spell.get();
    }

    public Skill skill() {
        return skill;
    }

    /** Its spell's power compared with casting from a spellbook. Legendary matches the starting staff. */
    public static double power(ItemStack stack) {
        Quality quality = SmithingPerks.qualityOf(stack);
        return switch (quality == null ? Quality.NONE : quality) {
            case NONE -> 0.8;
            case FINE -> 0.9;
            case SUPERIOR -> 1.0;
            case LEGENDARY -> 1.1;
        };
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.consume(stack); // the server knows about mana and cooldowns, and says what's wrong
        }
        String slot = hand == InteractionHand.MAIN_HAND ? SpellSelectionManager.MAINHAND : SpellSelectionManager.OFFHAND;
        // Cast as from a spellbook: scrolls are free, and whether spells on swords cost mana is a setting.
        if (!spell().attemptInitiateCast(stack, spell().getLevelFor(SPELL_LEVEL, player), level, player, CastSource.SPELLBOOK, true, slot)) {
            return InteractionResultHolder.fail(stack);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("bobquest.wand.casts", spell().getDisplayName(null)).withStyle(ChatFormatting.BLUE));
        lines.add(Component.translatable("bobquest.wand.numbers", Math.round(power(stack) * 100),
                Wands.manaCost(stack, spell().getManaCost(SPELL_LEVEL)),
                oneDecimal(Wands.cooldown(stack, spell().getSpellCooldown()) / 20.0)).withStyle(ChatFormatting.GRAY));
    }

    private static String oneDecimal(double number) {
        return number == Math.rint(number) ? String.valueOf((int) number) : String.format(java.util.Locale.ROOT, "%.1f", number);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return repair.is(ItemRegistry.ARCANE_ESSENCE.get());
    }

    @Override
    public int getEnchantmentValue() {
        return 14; // like iron
    }

    /** Wear would otherwise make the wand dip out of view at every cast. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }
}
