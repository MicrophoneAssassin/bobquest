package dev.bobquest.registry;

import java.util.function.Supplier;

import com.mojang.serialization.MapCodec;

import dev.bobquest.Bobquest;
import dev.bobquest.economy.CoinLootModifier;
import dev.bobquest.gear.GearLootModifier;
import dev.bobquest.perk.BookwormModifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModLootModifiers {
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Bobquest.MODID);

    public static final Supplier<MapCodec<BookwormModifier>> BOOKWORM = MODIFIERS.register("bookworm", () -> BookwormModifier.CODEC);
    public static final Supplier<MapCodec<CoinLootModifier>> CHEST_COINS = MODIFIERS.register("chest_coins", () -> CoinLootModifier.CODEC);
    public static final Supplier<MapCodec<GearLootModifier>> FOUND_GEAR = MODIFIERS.register("found_gear", () -> GearLootModifier.CODEC);

    private ModLootModifiers() {
    }

    public static void register(IEventBus modEventBus) {
        MODIFIERS.register(modEventBus);
    }
}
