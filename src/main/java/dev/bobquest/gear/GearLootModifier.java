package dev.bobquest.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.bobquest.Bobquest;
import dev.bobquest.economy.CoinLootModifier;
import dev.bobquest.economy.Coins;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * Gives gear in every generated chest (the ones that get coins) a chance of a quality. The Superior chance is
 * multiplied by the distance factor where the chest stands, and by {@code stash_factor} in a guarded place's stash.
 */
public class GearLootModifier extends LootModifier {
    public static final MapCodec<GearLootModifier> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance).and(instance.group(
            Codec.doubleRange(0, 1).fieldOf("fine_chance").forGetter(m -> m.fineChance),
            Codec.doubleRange(0, 1).fieldOf("superior_chance").forGetter(m -> m.superiorChance),
            Codec.doubleRange(0, 100).fieldOf("stash_factor").forGetter(m -> m.stashFactor)
    )).apply(instance, GearLootModifier::new));

    private final double fineChance;
    private final double superiorChance;
    private final double stashFactor;

    public GearLootModifier(LootItemCondition[] conditions, double fineChance, double superiorChance, double stashFactor) {
        super(conditions);
        this.fineChance = fineChance;
        this.superiorChance = superiorChance;
        this.stashFactor = stashFactor;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
        ResourceLocation table = context.getQueriedLootTableId();
        if (origin == null || !CoinLootModifier.isChest(table)
                || context.hasParam(LootContextParams.DAMAGE_SOURCE) || context.hasParam(LootContextParams.BLOCK_STATE)) {
            return loot;
        }
        double superior = superiorChance * Coins.distanceFactor(context.getLevel(), BlockPos.containing(origin))
                * (isStash(table) ? stashFactor : 1.0);
        for (ItemStack stack : loot) {
            FoundGear.roll(stack, fineChance, superior, context.getRandom());
        }
        return loot;
    }

    private static boolean isStash(ResourceLocation table) {
        return table.getNamespace().equals(Bobquest.MODID) && table.getPath().startsWith("chests/stash_");
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
