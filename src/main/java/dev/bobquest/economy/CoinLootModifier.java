package dev.bobquest.economy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * Adds coins to every generated chest (any loot table under {@code chests/}): between
 * {@code min_copper} and {@code max_copper}, times the distance factor where the chest stands.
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
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
        if (origin == null || !context.getQueriedLootTableId().getPath().startsWith("chests/")) {
            return loot;
        }
        int base = minCopper + context.getRandom().nextInt(maxCopper - minCopper + 1);
        int amount = (int) Math.round(base * Coins.distanceFactor(context.getLevel(), BlockPos.containing(origin)));
        loot.addAll(Coins.stacksFor(amount));
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
