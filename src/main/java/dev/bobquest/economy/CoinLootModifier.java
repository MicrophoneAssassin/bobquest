package dev.bobquest.economy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.bobquest.blessing.Blessing;
import dev.bobquest.blessing.Blessings;
import dev.bobquest.region.Regions;
import io.redspace.ironsspellbooks.IronsSpellbooks;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * Adds coins to every generated chest (see {@link #fillsChest}): between
 * {@code min_copper} and {@code max_copper}, times the distance factor where the chest stands.
 * A player with the Fortune blessing who opens it gets more coins, and stackable items may come doubled.
 */
public class CoinLootModifier extends LootModifier {
    public static final MapCodec<CoinLootModifier> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance).and(instance.group(
            Codec.INT.fieldOf("min_copper").forGetter(m -> m.minCopper),
            Codec.INT.fieldOf("max_copper").forGetter(m -> m.maxCopper)
    )).apply(instance, CoinLootModifier::new));

    private final int minCopper;
    private final int maxCopper;

    public CoinLootModifier(LootItemCondition[] conditions, int minCopper, int maxCopper) {
        super(conditions);
        this.minCopper = minCopper;
        this.maxCopper = Math.max(minCopper, maxCopper);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (!fillsChest(context)) {
            return loot;
        }
        boolean fortune = context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof Player player
                && Blessings.has(player, Blessing.FORTUNE);
        if (fortune) {
            for (ItemStack stack : loot) {
                if (stack.isStackable() && context.getRandom().nextFloat() < Blessings.FORTUNE_DOUBLE_CHANCE) {
                    stack.setCount(Math.min(stack.getMaxStackSize(), stack.getCount() * 2));
                }
            }
        }
        int base = minCopper + context.getRandom().nextInt(maxCopper - minCopper + 1);
        double factor = Regions.danger(context.getLevel(), BlockPos.containing(context.getParam(LootContextParams.ORIGIN))) * (fortune ? Blessings.FORTUNE_COINS : 1.0);
        int amount = (int) Math.round(base * factor);
        loot.addAll(Coins.stacksFor(amount));
        return loot;
    }

    /**
     * Whether this loot is for a generated chest. Pots and dispensers can use a chest's loot table too, but a coin
     * could push out the one item a pot holds, and a dispenser would shoot it. Iron's Spells builds bookshelves and
     * stores out of barrels, over a hundred in its citadel alone, so there only the chests count.
     */
    public static boolean fillsChest(LootContext context) {
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
        if (origin == null || !isChest(context.getQueriedLootTableId())
                || context.hasParam(LootContextParams.DAMAGE_SOURCE) || context.hasParam(LootContextParams.BLOCK_STATE)) {
            return false;
        }
        Block block = context.getLevel().getBlockState(BlockPos.containing(origin)).getBlock();
        if (block instanceof BarrelBlock && context.getQueriedLootTableId().getNamespace().equals(IronsSpellbooks.MODID)) {
            return false;
        }
        return !(block instanceof DecoratedPotBlock || block instanceof DispenserBlock);
    }

    /**
     * Whether a loot table is a generated chest's: any table with a {@code chests} folder (vanilla and most
     * mods have it first, YUNG's has {@code <dungeon>/chests/}), all of Structory's, which has no such folder,
     * and Towns and Towers' own, which are {@code kaisyn:village/} and {@code kaisyn:outpost/}.
     */
    public static boolean isChest(ResourceLocation table) {
        return table.getPath().startsWith("chests/") || table.getPath().contains("/chests/")
                || table.getNamespace().equals("structory") || table.getNamespace().equals("structory_towers")
                || table.getNamespace().equals("kaisyn") && (table.getPath().startsWith("village/") || table.getPath().startsWith("outpost/"));
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
