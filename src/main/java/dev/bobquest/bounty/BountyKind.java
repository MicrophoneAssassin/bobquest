package dev.bobquest.bounty;

import java.util.function.Predicate;

import com.mojang.serialization.Codec;

import dev.bobquest.skill.Skill;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * What a job can ask for. Mobs go by class, so variants count too, other mods' included.
 * Ids are saved with players' jobs and are also the lang keys ({@code bobquest.bounty.<id>}).
 */
public enum BountyKind implements StringRepresentable {
    ZOMBIES("zombies", 10, 18, 1, Items.ZOMBIE_HEAD, mob -> mob instanceof Zombie),
    SKELETONS("skeletons", 8, 18, 1, Items.SKELETON_SKULL, mob -> mob instanceof AbstractSkeleton),
    SPIDERS("spiders", 8, 16, 1, Items.SPIDER_EYE, mob -> mob instanceof Spider),
    CREEPERS("creepers", 5, 18, 1, Items.CREEPER_HEAD, mob -> mob instanceof Creeper),
    ENDERMEN("endermen", 4, 16, 2, Items.ENDER_PEARL, mob -> mob instanceof EnderMan),
    WITCHES("witches", 2, 14, 2, Items.GLASS_BOTTLE, mob -> mob instanceof Witch),
    ILLAGERS("illagers", 5, 20, 2, Items.CROSSBOW, mob -> mob instanceof AbstractIllager),

    /** Clear the place the job names. Never picked like the others, see {@link BountyPlaces}. */
    PLACE("place", 1, 36, 1, Items.FILLED_MAP, null, null, null),

    LOGS("logs", 32, 10, Skill.WOODCUTTING, Items.OAK_LOG, stack -> stack.is(ItemTags.LOGS)),
    COAL("coal", 16, 10, Skill.MINING, Items.COAL, stack -> stack.is(ItemTags.COALS)),
    IRON("iron", 10, 16, Skill.MINING, Items.IRON_INGOT, stack -> stack.is(Items.IRON_INGOT)),
    WHEAT("wheat", 24, 10, Skill.FARMING, Items.WHEAT, stack -> stack.is(Items.WHEAT)),
    POTATOES("potatoes", 24, 10, Skill.FARMING, Items.POTATO, stack -> stack.is(Items.POTATO)),
    FISH("fish", 8, 14, Skill.FISHING, Items.COD, stack -> stack.is(Items.COD) || stack.is(Items.SALMON)),
    BREAD("bread", 12, 12, Skill.COOKING, Items.BREAD, stack -> stack.is(Items.BREAD)),
    ARROWS("arrows", 32, 12, Skill.ARCHERY, Items.ARROW, stack -> stack.is(Items.ARROW));

    public static final Codec<BountyKind> CODEC = StringRepresentable.fromEnum(BountyKind::values);

    private final String id;
    /** How many an ordinary job asks for, and the copper it pays, at danger 1. */
    final int count;
    final int pay;
    /** The lowest danger level this is asked for at. */
    final int minDanger;
    private final Item icon;
    private final Predicate<LivingEntity> mob;
    private final Predicate<ItemStack> item;
    private final Skill skill;

    BountyKind(String id, int count, int pay, int minDanger, Item icon, Predicate<LivingEntity> mob) {
        this(id, count, pay, minDanger, icon, mob, null, null);
    }

    BountyKind(String id, int count, int pay, Skill skill, Item icon, Predicate<ItemStack> item) {
        this(id, count, pay, 1, icon, null, item, skill);
    }

    BountyKind(String id, int count, int pay, int minDanger, Item icon, Predicate<LivingEntity> mob,
            Predicate<ItemStack> item, Skill skill) {
        this.id = id;
        this.count = count;
        this.pay = pay;
        this.minDanger = minDanger;
        this.icon = icon;
        this.mob = mob;
        this.item = item;
        this.skill = skill;
    }

    /** Whether the job is to kill mobs, rather than to hand in items. */
    public boolean kill() {
        return mob != null;
    }

    /** Whether the job is to bring items. */
    public boolean handIn() {
        return item != null;
    }

    public boolean matches(LivingEntity entity) {
        return mob != null && mob.test(entity);
    }

    public boolean matches(ItemStack stack) {
        return item != null && !stack.isEmpty() && item.test(stack);
    }

    /** The skill a hand-in job teaches; null for the others, which teach the skill of the weapon used. */
    public Skill skill() {
        return skill;
    }

    public ItemStack icon() {
        return new ItemStack(icon);
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}
