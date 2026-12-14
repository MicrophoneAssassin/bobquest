package dev.bobquest.registry;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import dev.bobquest.Bobquest;
import dev.bobquest.artifact.Artifact;
import dev.bobquest.artifact.ArtifactItem;
import dev.bobquest.blessing.ShrineBlock;
import dev.bobquest.cooking.CookingPotBlock;
import dev.bobquest.cooking.CookingPotBlockEntity;
import dev.bobquest.economy.Coin;
import dev.bobquest.economy.ExchangeBlock;
import dev.bobquest.gear.Unique;
import dev.bobquest.magic.Wands;
import dev.bobquest.town.CharterBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Blocks, items and block entities. */
public final class ModBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Bobquest.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Bobquest.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Bobquest.MODID);

    public static final DeferredBlock<CookingPotBlock> COOKING_POT = BLOCKS.register("cooking_pot",
            () -> new CookingPotBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(2.0f, 6.0f)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.COPPER)
                    .noOcclusion()));
    public static final DeferredItem<BlockItem> COOKING_POT_ITEM = ITEMS.registerSimpleBlockItem(COOKING_POT);

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<CookingPotBlockEntity>> COOKING_POT_ENTITY = BLOCK_ENTITIES.register("cooking_pot",
            () -> BlockEntityType.Builder.of(CookingPotBlockEntity::new, COOKING_POT.get()).build(null));

    /** Coin exchange: emeralds for coins and back. */
    public static final DeferredBlock<ExchangeBlock> EXCHANGE = BLOCKS.register("coin_exchange",
            () -> new ExchangeBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.5f)
                    .sound(SoundType.WOOD)));
    public static final DeferredItem<BlockItem> EXCHANGE_ITEM = ITEMS.registerSimpleBlockItem(EXCHANGE);

    /** Offers the region's jobs. */
    public static final DeferredBlock<dev.bobquest.bounty.BountyBoardBlock> BOUNTY_BOARD = BLOCKS.register("bounty_board",
            () -> new dev.bobquest.bounty.BountyBoardBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.5f)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));
    public static final DeferredItem<BlockItem> BOUNTY_BOARD_ITEM = ITEMS.registerSimpleBlockItem(BOUNTY_BOARD);

    /** A shrine altar; its blessing is a block state property. Unbreakable outside creative. */
    public static final DeferredBlock<ShrineBlock> SHRINE = BLOCKS.register("shrine",
            () -> new ShrineBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(-1.0f, 3600000.0f)
                    .noLootTable()
                    .lightLevel(state -> 7)
                    .sound(SoundType.STONE)
                    .noOcclusion()));

    /** Town charter: claims or founds a town. Only its founder can break it; explosions can't. */
    public static final DeferredBlock<CharterBlock> CHARTER = BLOCKS.register("town_charter",
            () -> new CharterBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.5f, 3600000.0f)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));
    public static final DeferredItem<BlockItem> CHARTER_ITEM = ITEMS.registerSimpleBlockItem(CHARTER, new Item.Properties().stacksTo(1));

    /** Waystone: a fast travel point. Only its owner or an operator can break it; explosions can't. */
    public static final DeferredBlock<dev.bobquest.journal.WaystoneBlock> WAYSTONE = BLOCKS.register("waystone",
            () -> new dev.bobquest.journal.WaystoneBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(3.0f, 3600000.0f)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> 5)
                    .sound(SoundType.STONE)
                    .noOcclusion()));
    public static final DeferredItem<BlockItem> WAYSTONE_ITEM = ITEMS.registerSimpleBlockItem(WAYSTONE);

    /** The castle steward's table. Comes with the castle; unbreakable and without an item. */
    public static final DeferredBlock<dev.bobquest.castle.StewardTableBlock> STEWARD_TABLE = BLOCKS.register("steward_table",
            () -> new dev.bobquest.castle.StewardTableBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(-1.0f, 3600000.0f)
                    .noLootTable()
                    .sound(SoundType.WOOD)
                    .noOcclusion()));

    /** The castle forge's repair anvil. Comes with the forge; unbreakable and without an item. */
    public static final DeferredBlock<dev.bobquest.castle.MasterAnvilBlock> MASTER_ANVIL = BLOCKS.register("master_anvil",
            () -> new dev.bobquest.castle.MasterAnvilBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(-1.0f, 3600000.0f)
                    .noLootTable()
                    .sound(SoundType.ANVIL)
                    .noOcclusion()));

    /** A guarded place's stash. Placed with its guards; unbreakable and without an item. */
    public static final DeferredBlock<dev.bobquest.encounter.StashBlock> STASH = BLOCKS.register("stash",
            () -> new dev.bobquest.encounter.StashBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(-1.0f, 3600000.0f)
                    .noLootTable()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));

    /** The door of the castle treasury's shared vault. Comes with the treasury; unbreakable and without an item. */
    public static final DeferredBlock<dev.bobquest.castle.CastleVaultBlock> CASTLE_VAULT = BLOCKS.register("castle_vault",
            () -> new dev.bobquest.castle.CastleVaultBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(-1.0f, 3600000.0f)
                    .noLootTable()
                    .sound(SoundType.METAL)));

    /** An artifact's pedestal in the castle courtyard. Comes with the castle; unbreakable and without an item. */
    public static final DeferredBlock<dev.bobquest.artifact.PedestalBlock> ARTIFACT_PEDESTAL = BLOCKS.register("artifact_pedestal",
            () -> new dev.bobquest.artifact.PedestalBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(-1.0f, 3600000.0f)
                    .noLootTable()
                    .sound(SoundType.STONE)));

    static {
        for (Coin coin : Coin.values()) {
            DeferredItem<Item> item = ITEMS.registerSimpleItem(coin.id(), new Item.Properties());
            coin.bind(item);
        }
    }

    static {
        for (Unique unique : Unique.values()) {
            unique.bind(ITEMS.register(unique.id(), unique::create));
        }
    }

    static {
        for (Artifact artifact : Artifact.values()) {
            artifact.bind(ITEMS.register(artifact.id(), () -> new ArtifactItem(artifact)));
        }
    }

    static {
        Wands.register(ITEMS);
    }

    /** Pot meals, by id. Their buffs are in data/bobquest/data_maps/item/meal_buff.json. */
    public static final Map<String, DeferredItem<Item>> MEALS = new LinkedHashMap<>();

    static {
        for (String meal : new String[] {"hearty_stew", "miners_broth", "seaside_chowder", "hunters_ragout", "foragers_salad",
                "spiced_pork", "honey_chicken", "glowberry_porridge", "fireroot_chili", "kelp_noodle_soup"}) {
            MEALS.put(meal, ITEMS.registerSimpleItem(meal, new Item.Properties().stacksTo(16)
                    .food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.8f).build())));
        }
    }

    private ModBlocks() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(ModBlocks::addToCreativeTabs);
    }

    private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(COOKING_POT_ITEM, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            event.accept(EXCHANGE_ITEM, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            event.accept(BOUNTY_BOARD_ITEM, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            event.accept(CHARTER_ITEM, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            event.accept(WAYSTONE_ITEM, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            for (Coin coin : Coin.values()) {
                event.accept(coin.item(), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            }
            for (Artifact artifact : Artifact.values()) {
                event.accept(artifact.item(), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            }
        } else if (event.getTabKey() == CreativeModeTabs.COMBAT || event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            for (Unique unique : Unique.values()) {
                if (unique.isTool() == (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES)) {
                    event.accept(unique.item(), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
                }
            }
            if (event.getTabKey() == CreativeModeTabs.COMBAT) {
                Wands.ALL.values().forEach(wand -> event.accept(wand, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
            }
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            MEALS.values().forEach(meal -> event.accept(meal, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
        }
    }
}
