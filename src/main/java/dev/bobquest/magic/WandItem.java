package dev.bobquest.magic;

import java.util.List;
import java.util.function.Supplier;

import dev.bobquest.Bobquest;
import dev.bobquest.skill.Skill;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;

/**
 * A wand, the step between a spellbook and a staff: it casts the spell picked from the book, like a staff, but only
 * spells of its own element, which it makes stronger. Its power is an attribute of that element, so it counts for every
 * such spell cast while it's in the main hand, also with the cast key. Wear and bonuses are in {@link Focuses}.
 */
public class WandItem extends Item {
    /** How many casts a plain wand lasts. */
    public static final int USES = 250;
    /** Added to the power of its element's spells. A plain staff adds {@link Focuses#STAFF_POWER} to all spells. */
    public static final double POWER = 0.2;

    private final Supplier<SchoolType> school;
    private final Holder<Attribute> power;
    private final Skill skill;

    /** {@code power} is the element's spell power; {@code skill} is where shared kill XP goes while the wand is held. */
    public WandItem(Supplier<SchoolType> school, Holder<Attribute> power, Skill skill, Properties properties) {
        super(properties.durability(USES).attributes(ItemAttributeModifiers.builder().add(power,
                new AttributeModifier(Bobquest.id("wand_power"), POWER, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                EquipmentSlotGroup.MAINHAND).build()));
        this.school = school;
        this.power = power;
        this.skill = skill;
    }

    public SchoolType school() {
        return school.get();
    }

    Holder<Attribute> power() {
        return power;
    }

    public Skill skill() {
        return skill;
    }

    /** Casts the picked spell, the way Iron's does for a staff. Only in the main hand, where its power counts. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        SpellSelectionManager.SelectionOption picked = new SpellSelectionManager(player).getSelection();
        if (picked == null || picked.spellData.equals(SpellData.EMPTY) || picked.spellData.getSpell().getSchoolType() != school()) {
            if (!level.isClientSide()) {
                player.displayClientMessage(Component.translatable("bobquest.wand.wrong_spell", school().getDisplayName()), true);
            }
            return InteractionResultHolder.fail(stack); // leaves the click to what's in the other hand
        }
        if (level.isClientSide()) {
            return InteractionResultHolder.consume(stack); // the server knows about mana and cooldowns, and says what's wrong
        }
        AbstractSpell spell = picked.spellData.getSpell();
        if (!spell.attemptInitiateCast(stack, spell.getLevelFor(picked.spellData.getLevel(), player), level, player,
                picked.getCastSource(), true, SpellSelectionManager.MAINHAND)) {
            return InteractionResultHolder.fail(stack);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("bobquest.wand.casts", school().getDisplayName()).withStyle(ChatFormatting.GRAY));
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
