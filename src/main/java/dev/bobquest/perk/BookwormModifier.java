package dev.bobquest.perk;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.bobquest.skill.SkillService;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/** Bookworm: enchanted books in chests and fishing catches come out a level higher. */
public class BookwormModifier extends LootModifier {
    public static final MapCodec<BookwormModifier> CODEC = RecordCodecBuilder.mapCodec(
            instance -> codecStart(instance).apply(instance, BookwormModifier::new));

    public BookwormModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        Player player = looter(context.getParamOrNull(LootContextParams.THIS_ENTITY));
        if (player != null && SkillService.hasPerk(player, PerkList.ENCHANTING_BOOKWORM)) {
            for (ItemStack stack : loot) {
                if (stack.is(Items.ENCHANTED_BOOK)) {
                    EnchantingPerks.upgradeBook(stack);
                }
            }
        }
        return loot;
    }

    /** The player opening a chest, or the angler for fishing loot. */
    static Player looter(Entity entity) {
        if (entity instanceof Player player) {
            return player;
        }
        return entity instanceof FishingHook hook ? hook.getPlayerOwner() : null;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
