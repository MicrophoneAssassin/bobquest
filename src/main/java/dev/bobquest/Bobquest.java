package dev.bobquest;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import dev.bobquest.registry.ModArmorMaterials;
import dev.bobquest.registry.ModAttachments;
import dev.bobquest.registry.ModBlocks;
import dev.bobquest.registry.ModLootModifiers;
import dev.bobquest.registry.ModPotions;
import dev.bobquest.registry.ModProcessors;
import dev.bobquest.registry.ModRecipes;
import dev.bobquest.registry.ModDataMaps;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod(Bobquest.MODID)
public class Bobquest {
    public static final String MODID = "bobquest";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Bobquest(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(ModDataMaps::register);
        modEventBus.addListener(dev.bobquest.magic.Focuses::changeStaffs);
        modEventBus.addListener(dev.bobquest.network.UnlockPerkPayload::register);
        modEventBus.addListener(dev.bobquest.network.PartyActionPayload::register);
        modEventBus.addListener(dev.bobquest.network.SortContainerPayload::register);
        modEventBus.addListener(dev.bobquest.network.CharterActionPayload::register);
        modEventBus.addListener(dev.bobquest.network.JournalActionPayload::register);
        modEventBus.addListener(dev.bobquest.network.RegionMapPayload::register);
        modEventBus.addListener(dev.bobquest.network.RegionEnteredPayload::register);
        modEventBus.addListener(dev.bobquest.network.CastleActionPayload::register);
        modEventBus.addListener(dev.bobquest.network.BountyActionPayload::register);
        ModAttachments.register(modEventBus);
        ModLootModifiers.register(modEventBus);
        ModPotions.register(modEventBus);
        ModArmorMaterials.register(modEventBus);
        ModBlocks.register(modEventBus);
        dev.bobquest.registry.ModEffects.register(modEventBus);
        ModRecipes.register(modEventBus);
        ModProcessors.register(modEventBus);
        dev.bobquest.registry.ModStructures.register(modEventBus);
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        dev.bobquest.townspeople.Townspeople.setUp();
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("Bobquest loaded");
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
