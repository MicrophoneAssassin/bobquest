r"""
Single source of truth for Bobquest's generated structures.

Run from the repo root after editing:   python tools/structures.py

For each structure in STRUCTURES it writes the worldgen files Minecraft needs:
  data/bobquest/worldgen/structure/<name>.json          where and how it generates
  data/bobquest/worldgen/structure_set/<name>.json      how far apart copies are
  data/bobquest/worldgen/template_pool/<name>/start.json  which build(s) it picks from
  data/bobquest/worldgen/processor_list/<name>.json     biome palette, weathering, chest loot
and also:
  data/bobquest/tags/worldgen/structure/generated_places.json  (part of bobquest:discoverable)
  data/bobquest/tags/worldgen/structure/other_mod_places.json  (also part of it, all optional)
  data/bobquest/tags/worldgen/structure/<kind>.json      (dungeons, taverns, towers and so on, see KINDS)
  assets/bobquest/lang/en_us.json                        (place names, merged in)
  docs/STRUCTURES.md                                     (how to build, and the list)

The builds themselves are structure-block saves in data/bobquest/structure/<piece>.nbt.
Anything older than this script's output is overwritten; edit here, not in the JSON.
"""
import json
import pathlib
import sys
import zlib

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import nbt  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parent.parent
DATA = ROOT / "src/main/resources/data/bobquest"

# Builders use oak and cobblestone (and stone bricks); these palettes re-material a piece for the
# biome it lands in. Each swap replaces whole words of a block id (oak_stairs -> spruce_stairs) and
# keeps the block's facing; ids that don't exist after the swap are left alone. First match wins.
PALETTES = [
    ("#c:is_snowy", {"oak": "spruce"}),
    ("#minecraft:is_taiga", {"oak": "spruce"}),
    ("#c:is_desert", {"cobblestone": "sandstone", "stone_bricks": "cut_sandstone", "stone_brick": "sandstone",
                     "packed_mud": "sandstone", "dirt_path": "sand", "gravel": "sand"}),
    ("#minecraft:is_badlands", {"oak": "dark_oak", "cobblestone": "red_sandstone", "stone_bricks": "cut_red_sandstone",
                                "stone_brick": "red_sandstone"}),
    ("#minecraft:is_jungle", {"oak": "jungle", "cobblestone": "mossy_cobblestone", "stone_bricks": "mossy_stone_bricks",
                              "stone_brick": "mossy_stone_brick"}),
    ("#minecraft:is_savanna", {"oak": "acacia"}),
    ("#c:is_swamp", {"oak": "mangrove", "cobblestone": "mossy_cobblestone"}),
    ("minecraft:dark_forest", {"oak": "dark_oak"}),
    ("#c:is_birch_forest", {"oak": "birch"}),
    ("minecraft:cherry_grove", {"oak": "cherry"}),
]

# name: the structure id (bobquest:<name>) and the place name players see on discovery.
# pieces: [(template, weight)]; each copy picks one, so extra pieces are variants of the same place.
# biomes: a biome tag or id. spacing/separation: average and minimum chunks between copies.
# terrain: beard_thin (sits on the ground), beard_box, bury (sunk in), encapsulate, or none.
# palette: re-material by biome. weathering: (min, max) aging, picked per copy. loot: fills empty chests.
# placeholder: True until the group's build replaces Claude's stand-in.
#
# Towns and other multi-piece places use pools instead of pieces: {pool: dict(pieces=[(template or
# None for "nothing here", weight)], projection="rigid" or "terrain_matching", fallback=pool)}.
# Generation starts from the "start" pool and follows the jigsaw blocks in each build, which name
# pools as bobquest:<structure>/<pool>. size is how many jigsaw steps deep it goes (max 20),
# reach how far from the start pieces may go (max 128). start_y -1 sinks the start piece into the
# ground by one block, so its bottom layer replaces the ground instead of sitting on it.
# biomes may also be a list; the script then writes the tag bobquest:has_structure/<name>. Prefer biome
# tags to single biomes, so places also generate in the biomes other mods add.
#
# Places made of one generated building (see GENERATED below) use buildings instead of pieces:
# [(type, weight)], one picked per copy. weathering is then picked per copy in code, and above 0.5
# the building is also a collapsed ruin. max_slope: the most the ground under it may rise or fall,
# in blocks; steeper sites, and sites over water, are skipped.
#
# Towns laid out by code (dev.bobquest.structure.gen.TownPlanner) use town=True: a square with a well,
# roads, and generated buildings with roles along them. weathering is picked per town, max_slope is
# per building, and min_buildings is the fewest buildings a site must fit for a town to generate.
# Towns use terrain "none": each building clears and footings its own site, and roads follow the ground.
#
# exclusion: (structure set, chunks) keeps copies at least that far from that set's copies
# (vanilla allows one set), e.g. ("minecraft:villages", 8).
#
# wild=False: no structure set, so it never generates in new chunks. The structure stays registered, so
# worlds that already have copies still load, and /place structure still works.
STRUCTURES = [
    dict(name="ruined_watchtower", kind="towers", title="Ruined Watchtower", wild=False,
         buildings=[("watchtower", 1)], weathering=(0.55, 0.95), max_slope=4,
         biomes="#minecraft:is_overworld", spacing=24, separation=8, terrain="beard_thin",
         palette=True, loot="bobquest:chests/ruins", exclusion=("minecraft:villages", 4), discoverable=True),
    dict(name="homestead", title="Abandoned Homestead",
         buildings=[("cottage", 4), ("house", 1), ("longhouse", 1)], weathering=(0.2, 0.75), max_slope=3,
         biomes=["#c:is_plains", "#minecraft:is_forest", "#minecraft:is_taiga", "#minecraft:is_savanna",
                 "#minecraft:has_structure/village_plains", "#minecraft:has_structure/village_snowy",
                 "minecraft:meadow", "minecraft:cherry_grove"],
         spacing=28, separation=9, terrain="beard_thin",
         palette=True, loot="bobquest:chests/hamlet", exclusion=("minecraft:villages", 6), discoverable=True),
    dict(name="wayside_shrine", title="Wayside Shrine",
         buildings=[("shrine", 1)], weathering=(0.0, 0.4), max_slope=2,
         biomes="#minecraft:is_overworld", spacing=20, separation=6, terrain="beard_thin",
         palette=True, loot=None, exclusion=("minecraft:villages", 3), discoverable=True),
    # Forests are the lighter kinds only, so the palisade isn't buried in trees. The camp also has an encounter file.
    dict(name="bandit_camp", title="Bandit Camp",
         buildings=[("bandit_camp", 1)], weathering=(0.0, 0.15), max_slope=3,
         biomes=["#c:is_plains", "#minecraft:is_savanna", "#c:is_desert",
                 "#minecraft:has_structure/village_plains", "minecraft:meadow", "minecraft:forest",
                 "minecraft:birch_forest", "minecraft:taiga", "minecraft:snowy_plains"],
         spacing=34, separation=12, terrain="beard_thin",
         palette=True, loot="bobquest:chests/bandit_camp", exclusion=("minecraft:villages", 8), discoverable=True),
    dict(name="hamlet", kind="settlements", title="Abandoned Hamlet",
         town=True, weathering=(0.1, 0.5), max_slope=3, min_buildings=4,
         biomes=["#minecraft:has_structure/village_plains", "#minecraft:has_structure/village_savanna",
                 "#minecraft:has_structure/village_snowy", "#minecraft:has_structure/village_taiga",
                 "#minecraft:has_structure/village_desert", "#c:is_plains", "minecraft:meadow", "minecraft:forest",
                 "minecraft:birch_forest", "minecraft:cherry_grove"],
         spacing=36, separation=12, terrain="none", exclusion=("minecraft:villages", 10),
         palette=True, loot="bobquest:chests/hamlet", discoverable=True),
]

# Builds placed by code rather than spread by world generation; only their processor list is written.
# The starter tavern is built at spawn in new worlds (dev.bobquest.structure.StarterTavern). A data
# structure block with the metadata "spawn" marks where players appear.
SPECIAL = [
    dict(name="starter_tavern", title="Starter Tavern", pieces=[("starter_tavern", 1)],
         palette=True, weathering=None, loot="bobquest:chests/starter_tavern", placeholder=True,
         where="At spawn in each new world. New players, and players without a bed, start inside it."),
]

# Buildings made by code from a seed (dev.bobquest.structure.gen.BuildingType), not from saved builds.
# Only their processor list (bobquest:generated/<name>: biome palette and chest loot) is written here;
# weathering is chosen per building. Preview one with /bobquest generate <name> [seed] [weathering].
GENERATED = [
    dict(name="cottage", title="Cottage", loot="bobquest:chests/hamlet",
         about="One story, 5 to 9 wide, timber frame or stone, sometimes a chimney with a furnace."),
    dict(name="house", title="House", loot="bobquest:chests/hamlet",
         about="Two stories joined by a ladder, often a stone ground floor; kitchen below, beds above."),
    dict(name="longhouse", title="Longhouse", loot="bobquest:chests/hamlet",
         about="A long hall 11 to 15 wide with several beds, sometimes with a loft."),
    dict(name="watchtower", title="Watchtower", loot="bobquest:chests/ruins",
         about="A stone shaft 10 to 15 high with a ladder, arrow slits and an overhanging lookout, "
               "topped with battlements or a pyramid roof."),
    dict(name="smithy", title="Smithy", loot="bobquest:chests/smithy",
         about="A town smithy: a forge (blast furnace under the chimney), anvil, smithing table, grindstone, "
               "a quenching tub and the smith's bed. Its chests use the smithy loot."),
    dict(name="tavern", title="Tavern", loot="bobquest:chests/tavern",
         about="A long hall with tables and chairs, a kitchen corner with a cooking pot and a smoker, "
               "barrels, and beds to rent (in the loft when there is one). Its chests use the tavern loot."),
    dict(name="alchemist", title="Alchemist", loot="bobquest:chests/alchemist",
         about="A house with brewing stands, a cauldron and bookshelves; one or two stories. "
               "Its chests hold alchemy ingredients."),
    dict(name="shrine", title="Shrine", loot=None,
         about="A 5 by 5 stone platform with a shrine altar, under a slab roof on four pillars or ringed by "
               "three standing stones. Its blessing is Night, Wind or Hunt, or (rarer, 1000+ blocks from the "
               "world's centre) Fortune or Learning. Stone, Ward and Hearth shrines stand only at the starter tavern."),
    dict(name="well", title="Well", loot=None,
         about="A 5 by 5 well for a town square: a stone rim round a water shaft, four posts and a roof."),
    dict(name="field", title="Field", loot=None,
         about="A fenced field of one crop, 7 or 9 wide, watered by a channel, with a gate at the front."),
    dict(name="bandit_camp", title="Bandit Camp", loot="bobquest:chests/bandit_camp",
         about="A camp 19 to 25 wide and 20 to 25 deep: a log palisade with a gate, sometimes a gap in one side, "
               "a smoky campfire with log seats, the leader's striped tent at the back, two to five small tents or "
               "awnings, a low lookout with a ladder, and barrels, hay and log piles along the palisade. Bandits "
               "only appear in camps from world generation, not in ones built with the command."),
]

# What kind of place a structure is. Each kind is a structure tag, bobquest:<kind>, for features that treat
# kinds differently; a structure has one kind or none. Vanilla's are here, ours have a "kind" in STRUCTURES.
KINDS = {
    "dungeons": ["stronghold", "mansion", "jungle_pyramid", "desert_pyramid", "ancient_city", "trial_chambers",
                 "fortress", "bastion_remnant", "end_city"],
    "taverns": [],
    "towers": ["pillager_outpost"],
    "settlements": ["village_plains", "village_desert", "village_savanna", "village_snowy", "village_taiga"],
    "ocean_structures": ["monument", "ocean_ruin_cold", "ocean_ruin_warm", "shipwreck", "shipwreck_beached"],
}

# Places from other mods that count as discoveries when that mod is installed, and their names, by kind (None for
# places without one). Each goes in the tags as an optional entry, so nothing happens without the mod, and a wrong
# id fails silently: check ids against the mod's files. Checked 2026-12-11 against YUNG's Better Dungeons 5.1.4,
# Structory 1.3.14 and Structory: Towers 1.0.15, and 2026-12-12 against Dungeons and Taverns 4.4.4 (the jar) and
# Towns and Towers 1.13.11 (its source). Left out of Dungeons and Taverns: wells, deepslate_camp and
# underground_house, too small or common for a title card. Iron's Spells (required) was checked 2026-12-12
# against 1.21.1-3.16.4, and Friends&Foes 2026-12-13 against 5.0.7. Towns and Towers' "exclusives" need biome mods.
OTHER_MODS = {
    "Iron's Spells 'n Spellbooks": {
        "dungeons": {
            "irons_spellbooks:ancient_battleground": "Legion Outpost",
            "irons_spellbooks:catacombs": "Ancient Catacombs",
            "irons_spellbooks:citadel": "The Citadel",
            "irons_spellbooks:evoker_fort": "Evoker Fort",
            "irons_spellbooks:ice_spider_den": "Ice Spider Den",
        },
        "towers": {
            "irons_spellbooks:mountain_tower": "Mountain Tower",
            "irons_spellbooks:pyromancer_tower": "Pyromancer's Tower",
        },
        None: {
            "irons_spellbooks:impaled_icebreaker": "Impaled Icebreaker",
            "irons_spellbooks:mangrove_hut": "Mangrove Hut",
        },
    },
    "YUNG's Better Dungeons": {
        "dungeons": {
            "betterdungeons:small_dungeon": "Small Dungeon",
            "betterdungeons:spider_dungeon": "Spider Cave",
            "betterdungeons:skeleton_dungeon": "Catacombs",
            "betterdungeons:zombie_dungeon": "Zombie Dungeon",
            "betterdungeons:small_nether_dungeon": "Small Nether Dungeon",
        },
    },
    "Structory": {
        "dungeons": {
            "structory:graveyard": "Old Graveyard",
        },
        "towers": {
            "structory:firetower": "Firetower",
        },
        None: {
            "structory:abandoned_camp": "Abandoned Camp",
            "structory:abandoned_chapel": "Abandoned Chapel",
            "structory:boat": "Moored Boat",
            "structory:dense_forest_ruin": "Forest Ruin",
            "structory:jungle_ruin": "Jungle Ruin",
            "structory:northern_ruin": "Northern Ruin",
            "structory:old_manor": "Old Manor",
            "structory:outcast_villager_desert": "Desert Outcasts",
            "structory:outcast_villager_grassy": "Outcast Settlement",
            "structory:ruin_grassy": "Overgrown Ruin",
            "structory:swamp_ruin": "Swamp Ruin",
            "structory:taiga_ruin_surface": "Taiga Ruin",
            "structory:taiga_ruin_underground": "Buried Taiga Ruin",
        },
    },
    "Structory: Towers": {
        "towers": {
            "structory_towers:engineer_tower": "Engineer's Tower",
            "structory_towers:farmer_outpost": "Farmer's Outpost",
            "structory_towers:foraging_outpost": "Forager's Outpost",
            "structory_towers:lighthouse": "Lighthouse",
            "structory_towers:mirage_outpost": "Mirage Outpost",
            "structory_towers:nomad_outpost": "Nomad Outpost",
            "structory_towers:pillager_lookout": "Pillager Lookout",
            "structory_towers:quarter_outpost": "Quarter Outpost",
            "structory_towers:small_firetower": "Small Firetower",
            "structory_towers:taiga_outpost": "Taiga Outpost",
            "structory_towers:wizard_tower": "Wizard's Tower",
            "structory_towers:nether/fortress_tower": "Fortress Tower",
            "structory_towers:nether/strange_outpost": "Strange Outpost",
            "structory_towers:nether/warped_outpost": "Warped Outpost",
            "structory_towers:end/end_tower": "End Tower",
        },
        "ocean_structures": {
            "structory_towers:ocean_pillar": "Ocean Pillar",
        },
        None: {
            "structory_towers:ancient_temple": "Ancient Temple",
            "structory_towers:great_toadstool": "Great Toadstool",
            "structory_towers:overgrown_mangrove": "Overgrown Mangrove",
            "structory_towers:sacred_relic_temple": "Sacred Relic Temple",
            "structory_towers:warped_greatsword": "Warped Greatsword",
        },
    },
    # Left out: its rubble piles, and two structures it has but never generates.
    "Terralith": {
        "dungeons": {
            "terralith:spire": "Frozen Spire",
            "terralith:mage_complex": "Mage Complex",
            "terralith:underground/frosted_dungeon": "Frosted Dungeon",
        },
        "towers": {
            "terralith:mage_tower": "Mage Tower",
            "terralith:mage_tower_spring": "Spring Mage Tower",
            "terralith:mage_tower_summer": "Summer Mage Tower",
            "terralith:mage_tower_autumn": "Autumn Mage Tower",
            "terralith:mage_tower_winter": "Winter Mage Tower",
            "terralith:underground/sunken_tower": "Sunken Tower",
        },
        "settlements": {
            "terralith:fortified_village": "Fortified Village",
            "terralith:fortified_desert_village": "Fortified Desert Village",
        },
        None: {
            "terralith:desert_outpost": "Desert Outpost",
            "terralith:glacial_hut": "Glacial Hut",
            "terralith:igloo": "Highland Igloo",
            "terralith:valley_lodge": "Valley Lodge",
            "terralith:witch_hut": "Witch Hut",
            "terralith:underground/giant_bee_hive": "Giant Bee Hive",
            "terralith:underground/mining_outpost": "Underground Mining Outpost",
            "terralith:underground/oak_cabin": "Buried Cabin",
            "terralith:underground/old_refinery": "Old Refinery",
        },
    },
    "Dungeons and Taverns": {
        "dungeons": {
            "nova_structures:badlands_miner_outpost": "Badlands Mining Outpost",
            "nova_structures:bunker": "Bunker",
            "nova_structures:creeping_crypt": "Creeping Crypt",
            "nova_structures:undead_crypt": "Undead Crypt",
            "nova_structures:desert_ruins": "Desert Ruins",
            "nova_structures:jungle_ruins": "Jungle Ruins",
            "nova_structures:illager_hideout": "Illager Hideout",
            "nova_structures:illager_manor": "Illager Manor",
            "nova_structures:lone_citadel": "Lone Citadel",
            "nova_structures:stray_fort": "Stray Fort",
            "nova_structures:toxic_lair": "Toxic Lair",
            "nova_structures:witch_villa": "Witch Villa",
            "nova_structures:end_castle": "End Castle",
            "nova_structures:nether_keep": "Nether Keep",
            "nova_structures:nether_port": "Nether Port",
            "nova_structures:piglin_donjon": "Piglin Donjon",
            "nova_structures:piglin_outstation": "Piglin Outstation",
            "nova_structures:hamlet": "Piglin Hamlet",
            "nova_structures:shrine_tower": "Shrine Tower",
            "nova_structures:shrine_combat_tier_1": "Combat Shrine",
            "nova_structures:shrine_combat_tier_2": "Combat Shrine",
            "nova_structures:shrine_combat_tier_3": "Combat Shrine",
            "nova_structures:shrine_combat_tier_4": "Combat Shrine",
            "nova_structures:shrine_combat_tier_5": "Combat Shrine",
        },
        "taverns": {
            "nova_structures:tavern_acacia": "Acacia Tavern",
            "nova_structures:tavern_birch": "Birch Tavern",
            "nova_structures:tavern_cherry": "Cherry Tavern",
            "nova_structures:tavern_dark_oak": "Dark Oak Tavern",
            "nova_structures:tavern_desert": "Desert Tavern",
            "nova_structures:tavern_jungle": "Jungle Tavern",
            "nova_structures:tavern_mangrove": "Mangrove Tavern",
            "nova_structures:tavern_oak": "Oak Tavern",
            "nova_structures:tavern_snowy": "Snowy Tavern",
            "nova_structures:tavern_spruce": "Spruce Tavern",
            "nova_structures:tavern_swamp": "Swamp Tavern",
        },
        "towers": {
            "nova_structures:firewatch_tower_birch": "Birch Firewatch Tower",
            "nova_structures:firewatch_tower_cherry": "Cherry Firewatch Tower",
            "nova_structures:firewatch_tower_dark_oak": "Dark Oak Firewatch Tower",
            "nova_structures:firewatch_tower_forest": "Forest Firewatch Tower",
            "nova_structures:firewatch_tower_jungle": "Jungle Firewatch Tower",
            "nova_structures:firewatch_tower_mangrove": "Mangrove Firewatch Tower",
            "nova_structures:firewatch_tower_savanna": "Savanna Firewatch Tower",
            "nova_structures:firewatch_tower_swamp": "Swamp Firewatch Tower",
            "nova_structures:firewatch_tower_taiga": "Taiga Firewatch Tower",
            "nova_structures:nether_skeleton_tower_crimson": "Crimson Skeleton Tower",
            "nova_structures:nether_skeleton_tower_soul": "Soul Sand Skeleton Tower",
            "nova_structures:nether_skeleton_tower_warped": "Warped Skeleton Tower",
            "nova_structures:nether_skeleton_tower_waste": "Nether Skeleton Tower",
            "nova_structures:end_lighthouse": "End Lighthouse",
        },
        "settlements": {
            "nova_structures:village_birch": "Birch Village",
            "nova_structures:village_jungle": "Jungle Village",
            "nova_structures:village_swamp": "Swamp Village",
        },
        "ocean_structures": {
            "nova_structures:conduit_ruin": "Conduit Ruin",
            "nova_structures:trident_trial_monument": "Trident Trial Monument",
        },
        None: {
            "nova_structures:illager_camp": "Illager Camp",
            "nova_structures:piglin_camp": "Piglin Camp",
            "nova_structures:ruin_town": "Ruined Town",
            "nova_structures:wild_ruin": "Wild Ruin",
            "nova_structures:mangrove_witch_hut": "Mangrove Witch Hut",
            "nova_structures:end_ship": "End Ship",
            "nova_structures:skeleton_camp_crimson": "Crimson Skeleton Camp",
            "nova_structures:skeleton_camp_soul": "Soul Sand Skeleton Camp",
            "nova_structures:skeleton_camp_warped": "Warped Skeleton Camp",
            "nova_structures:skeleton_camp_waste": "Nether Skeleton Camp",
            "nova_structures:remnant_bee_keeper": "Beekeeper's Remnant",
            "nova_structures:remnant_big_remnant": "Large Remnant",
            "nova_structures:remnant_big_remnant_2": "Large Remnant",
            "nova_structures:remnant_big_remnant_3": "Large Remnant",
            "nova_structures:remnant_birch_graveyard": "Birch Graveyard",
            "nova_structures:remnant_bridge_remnant": "Bridge Remnant",
            "nova_structures:remnant_bunny_base": "Rabbit Burrow",
            "nova_structures:remnant_classic_village": "Forgotten Village",
            "nova_structures:remnant_desert_remnant": "Desert Remnant",
            "nova_structures:remnant_forest_smith": "Forest Smithy",
            "nova_structures:remnant_frog_ranch": "Frog Ranch",
            "nova_structures:remnant_graveyard": "Forgotten Graveyard",
            "nova_structures:remnant_medium_remnant": "Old Remnant",
            "nova_structures:remnant_medium_remnant_2": "Old Remnant",
            "nova_structures:remnant_miner_hut": "Miner's Hut",
            "nova_structures:remnant_mud_brick_constructor": "Mud Brick Works",
            "nova_structures:remnant_ominous_shop": "Ominous Shop",
            "nova_structures:remnant_ruin_farmer": "Ruined Farm",
            "nova_structures:remnant_ruin_smith": "Ruined Smithy",
            "nova_structures:remnant_sawmill": "Old Sawmill",
            "nova_structures:remnant_school_remnant": "Old Schoolhouse",
            "nova_structures:remnant_taiga_castle": "Taiga Castle",
            "nova_structures:remnant_woodland_hud": "Woodland Hut",
            "nova_structures:remnant_zombie_horse_ranch": "Zombie Horse Ranch",
        },
    },
    "Towns and Towers": {
        "dungeons": {
            "towns_and_towers:mimic_desert": "Strange Desert Temple",
        },
        "towers": {
            "towns_and_towers:pillager_outpost_badlands": "Badlands Outpost",
            "towns_and_towers:pillager_outpost_beach": "Beach Outpost",
            "towns_and_towers:pillager_outpost_birch_forest": "Birch Forest Outpost",
            "towns_and_towers:pillager_outpost_desert": "Desert Outpost",
            "towns_and_towers:pillager_outpost_flower_forest": "Flower Forest Outpost",
            "towns_and_towers:pillager_outpost_forest": "Forest Outpost",
            "towns_and_towers:pillager_outpost_grove": "Grove Outpost",
            "towns_and_towers:pillager_outpost_jungle": "Jungle Outpost",
            "towns_and_towers:pillager_outpost_meadow": "Meadow Outpost",
            "towns_and_towers:pillager_outpost_mushroom_fields": "Mushroom Fields Outpost",
            "towns_and_towers:pillager_outpost_old_growth_taiga": "Old Growth Taiga Outpost",
            "towns_and_towers:pillager_outpost_savanna": "Savanna Outpost",
            "towns_and_towers:pillager_outpost_savanna_plateau": "Savanna Plateau Outpost",
            "towns_and_towers:pillager_outpost_snowy_beach": "Snowy Beach Outpost",
            "towns_and_towers:pillager_outpost_snowy_plains": "Snowy Plains Outpost",
            "towns_and_towers:pillager_outpost_snowy_slopes": "Snowy Slopes Outpost",
            "towns_and_towers:pillager_outpost_snowy_taiga": "Snowy Taiga Outpost",
            "towns_and_towers:pillager_outpost_sparse_jungle": "Sparse Jungle Outpost",
            "towns_and_towers:pillager_outpost_sunflower_plains": "Sunflower Plains Outpost",
            "towns_and_towers:pillager_outpost_swamp": "Swamp Outpost",
            "towns_and_towers:pillager_outpost_taiga": "Taiga Outpost",
            "towns_and_towers:pillager_outpost_wooded_badlands": "Wooded Badlands Outpost",
            "towns_and_towers:exclusives/pillager_outpost_classic": "Classic Outpost",
            "towns_and_towers:exclusives/pillager_outpost_iberian": "Iberian Outpost",
            "towns_and_towers:exclusives/pillager_outpost_mediterranean": "Mediterranean Outpost",
            "towns_and_towers:exclusives/pillager_outpost_nilotic": "Nilotic Outpost",
            "towns_and_towers:exclusives/pillager_outpost_oriental": "Oriental Outpost",
            "towns_and_towers:exclusives/pillager_outpost_rustic": "Rustic Outpost",
            "towns_and_towers:exclusives/pillager_outpost_swedish": "Swedish Outpost",
            "towns_and_towers:exclusives/pillager_outpost_tudor": "Tudor Outpost",
        },
        "settlements": {
            "towns_and_towers:village_badlands": "Badlands Village",
            "towns_and_towers:village_beach": "Beach Village",
            "towns_and_towers:village_birch_forest": "Birch Forest Village",
            "towns_and_towers:village_flower_forest": "Flower Forest Village",
            "towns_and_towers:village_forest": "Forest Village",
            "towns_and_towers:village_grove": "Grove Village",
            "towns_and_towers:village_jungle": "Jungle Village",
            "towns_and_towers:village_meadow": "Meadow Village",
            "towns_and_towers:village_mushroom_fields": "Mushroom Fields Village",
            "towns_and_towers:village_old_growth_taiga": "Old Growth Taiga Village",
            "towns_and_towers:village_savanna_plateau": "Savanna Plateau Village",
            "towns_and_towers:village_snowy_slopes": "Snowy Slopes Village",
            "towns_and_towers:village_snowy_taiga": "Snowy Taiga Village",
            "towns_and_towers:village_sparse_jungle": "Sparse Jungle Village",
            "towns_and_towers:village_sunflower_plains": "Sunflower Plains Village",
            "towns_and_towers:village_swamp": "Swamp Village",
            "towns_and_towers:village_wooded_badlands": "Wooded Badlands Village",
            "towns_and_towers:exclusives/village_classic": "Classic Village",
            "towns_and_towers:exclusives/village_iberian": "Iberian Village",
            "towns_and_towers:exclusives/village_mediterranean": "Mediterranean Village",
            "towns_and_towers:exclusives/village_nilotic": "Nilotic Village",
            "towns_and_towers:exclusives/village_piglin": "Piglin Village",
            "towns_and_towers:exclusives/village_rustic": "Rustic Village",
            "towns_and_towers:exclusives/village_swedish": "Swedish Village",
            "towns_and_towers:exclusives/village_tudor": "Tudor Village",
            "towns_and_towers:exclusives/village_wandering_trader_camp": "Wandering Trader's Camp",
        },
        "ocean_structures": {
            "towns_and_towers:village_ocean": "Villager Ship",
            "towns_and_towers:pillager_outpost_ocean": "Pillager Ship",
            "towns_and_towers:wreckage_ocean": "Ship Wreckage",
        },
    },
    "Friends&Foes": {
        "dungeons": {
            "friendsandfoes:citadel": "Wildfire Citadel",
        },
        None: {
            "friendsandfoes:iceologer_cabin": "Iceologer's Cabin",
            "friendsandfoes:illusioner_shack": "Illusioner's Shack",
            "friendsandfoes:illusioner_training_grounds": "Illusioner's Training Grounds",
        },
    },
}


def other_places():
    """Every place from another mod: id to name."""
    return {i: title for kinds in OTHER_MODS.values() for places in kinds.values() for i, title in places.items()}


TERRAIN = {"beard_thin", "beard_box", "bury", "encapsulate", "none"}


def generated(s):
    return "buildings" in s or s.get("town", False)


def pools(s):
    """The structure's pools; a plain pieces list is a single rigid start pool."""
    if generated(s):
        return {}
    if "pools" in s:
        return s["pools"]
    return {"start": dict(pieces=s["pieces"])}


def templates(s):
    return sorted({piece for pool in pools(s).values() for piece, _ in pool["pieces"] if piece})


def check():
    kinds = [kind for mod in OTHER_MODS.values() for kind in mod] + [s.get("kind") for s in STRUCTURES]
    assert set(kinds) <= {None, *KINDS}, f"unknown kinds: {set(kinds) - {None, *KINDS}}"
    ids = [i for mod in OTHER_MODS.values() for places in mod.values() for i in places]
    assert len(ids) == len(set(ids)), f"listed twice: {sorted({i for i in ids if ids.count(i) > 1})}"
    names = set()
    for s in STRUCTURES:
        n = s["name"]
        assert n not in names, f"duplicate structure {n}"
        names.add(n)
        assert s["terrain"] in TERRAIN, f"{n}: terrain must be one of {sorted(TERRAIN)}"
        assert s["separation"] < s["spacing"], f"{n}: separation must be less than spacing"
        if generated(s):
            kinds = {g["name"] for g in GENERATED}
            for kind, weight in s.get("buildings", []):
                assert kind in kinds, f"{n}: unknown building type {kind}; types are {sorted(kinds)}"
                assert weight >= 1
            lo, hi = s["weathering"]
            assert 0 <= lo <= hi <= 1, f"{n}: weathering must be 0 to 1, low first"
            continue
        assert 1 <= s.get("size", 1) <= 20, f"{n}: size must be 1 to 20"
        assert s.get("reach", 80) <= 128, f"{n}: reach must be at most 128"
        p = pools(s)
        assert "start" in p, f"{n}: needs a start pool"
        for pool_name, pool in p.items():
            assert pool.get("projection", "rigid") in ("rigid", "terrain_matching"), f"{n}/{pool_name}: bad projection"
            assert pool.get("fallback") in (None, *p), f"{n}/{pool_name}: fallback {pool['fallback']} isn't a pool"
            for piece, weight in pool["pieces"]:
                assert weight >= 1
                if piece:
                    path = DATA / "structure" / f"{piece}.nbt"
                    assert path.exists(), f"{n}: missing build {path.relative_to(ROOT)}"
        check_jigsaws(s)
    for s in SPECIAL:
        for piece, _ in s["pieces"]:
            assert (DATA / "structure" / f"{piece}.nbt").exists(), f"{s['name']}: missing build {piece}.nbt"


def check_jigsaws(s):
    """Every jigsaw must name one of this structure's pools, and every target must match some jigsaw's name."""
    n, p = s["name"], pools(s)
    found = []
    for piece in templates(s):
        for pos, orientation, data in nbt.jigsaws(nbt.load(DATA / "structure" / f"{piece}.nbt")):
            found.append((piece, pos, data))
    names = {data.get("name") for _, _, data in found}
    used = {"start"}
    for piece, pos, data in found:
        where = f"{n}: jigsaw at {list(pos)} in {piece}.nbt"
        pool = data.get("pool", "minecraft:empty")
        if pool != "minecraft:empty":
            prefix = f"bobquest:{n}/"
            assert pool.startswith(prefix) and pool[len(prefix):] in p, \
                f"{where} uses pool {pool}; this structure's pools are " + ", ".join(prefix + k for k in p)
            used.add(pool[len(prefix):])
            target = data.get("target", "minecraft:empty")
            assert target in names, f"{where} targets {target}, but no jigsaw in {n} has that name"
    used |= {pool.get("fallback") for k, pool in p.items() if k in used} - {None}
    unused = set(p) - used
    assert not unused, f"{n}: no jigsaw leads to pool(s) {sorted(unused)}"


def write_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")


def processors(s):
    out = []
    if s["palette"]:
        out.append({"processor_type": "bobquest:biome_palette",
                    "palettes": [{"biomes": b, "swaps": swaps} for b, swaps in PALETTES]})
    if s["weathering"]:
        lo, hi = s["weathering"]
        out.append({"processor_type": "bobquest:weathering", "min": lo, "max": hi})
    if s["loot"]:
        out.append({"processor_type": "bobquest:chest_loot", "loot_table": s["loot"]})
    return {"processors": out}


def write_worldgen():
    for folder in [DATA / "worldgen" / kind for kind in ("structure", "structure_set", "template_pool",
                                                          "processor_list")] + [DATA / "tags/worldgen/biome/has_structure"]:
        if folder.exists():
            for old in folder.rglob("*.json"):
                old.unlink()
    for s in STRUCTURES:
        n = s["name"]
        biomes = s["biomes"]
        if isinstance(biomes, list):
            write_json(DATA / f"tags/worldgen/biome/has_structure/{n}.json", {"values": biomes})
            biomes = f"#bobquest:has_structure/{n}"
        placement = {"type": "minecraft:random_spread", "spacing": s["spacing"], "separation": s["separation"],
                     "salt": zlib.crc32(n.encode()) & 0x7FFFFFFF}
        if "exclusion" in s:
            placement["exclusion_zone"] = {"other_set": s["exclusion"][0], "chunk_count": s["exclusion"][1]}
        if s.get("wild", True):
            write_json(DATA / f"worldgen/structure_set/{n}.json", {
                "structures": [{"structure": f"bobquest:{n}", "weight": 1}], "placement": placement})
        if s.get("town"):
            write_json(DATA / f"worldgen/structure/{n}.json", {
                "type": "bobquest:town",
                "biomes": biomes,
                "step": "surface_structures",
                "spawn_overrides": {},
                "terrain_adaptation": s["terrain"],
                "min_weathering": s["weathering"][0],
                "max_weathering": s["weathering"][1],
                "max_slope": s["max_slope"],
                "min_buildings": s["min_buildings"],
                "processors": f"bobquest:{n}",
            })
            write_json(DATA / f"worldgen/processor_list/{n}.json", processors(dict(s, weathering=None)))
            continue
        if generated(s):
            write_json(DATA / f"worldgen/structure/{n}.json", {
                "type": "bobquest:generated",
                "biomes": biomes,
                "step": "surface_structures",
                "spawn_overrides": {},
                "terrain_adaptation": s["terrain"],
                "buildings": [{"type": kind, "weight": w} for kind, w in s["buildings"]],
                "min_weathering": s["weathering"][0],
                "max_weathering": s["weathering"][1],
                "max_slope": s["max_slope"],
                "processors": f"bobquest:{n}",
            })
            write_json(DATA / f"worldgen/processor_list/{n}.json", processors(dict(s, weathering=None)))
            continue
        write_json(DATA / f"worldgen/structure/{n}.json", {
            "type": "minecraft:jigsaw",
            "biomes": biomes,
            "step": "surface_structures",
            "spawn_overrides": {},
            "terrain_adaptation": s["terrain"],
            "start_pool": f"bobquest:{n}/start",
            "size": s.get("size", 1),
            "start_height": {"absolute": s.get("start_y", 0)},
            "project_start_to_heightmap": "WORLD_SURFACE_WG",
            "max_distance_from_center": s.get("reach", 80),
            "use_expansion_hack": False,
        })
        for pool_name, pool in pools(s).items():
            projection = pool.get("projection", "rigid")
            fallback = pool.get("fallback")
            write_json(DATA / f"worldgen/template_pool/{n}/{pool_name}.json", {
                "fallback": f"bobquest:{n}/{fallback}" if fallback else "minecraft:empty",
                "elements": [{"weight": w, "element": {
                    "element_type": "minecraft:single_pool_element",
                    "location": f"bobquest:{piece}",
                    "processors": f"bobquest:{n}",
                    "projection": projection,
                } if piece else {"element_type": "minecraft:empty_pool_element"}} for piece, w in pool["pieces"]],
            })
        write_json(DATA / f"worldgen/processor_list/{n}.json", processors(s))
    for s in SPECIAL:
        write_json(DATA / f"worldgen/processor_list/{s['name']}.json", processors(s))
    for g in GENERATED:
        write_json(DATA / f"worldgen/processor_list/generated/{g['name']}.json",
                   processors(dict(palette=True, weathering=None, loot=g["loot"])))
    write_json(DATA / "tags/worldgen/structure/generated_places.json",
               {"values": [f"bobquest:{s['name']}" for s in STRUCTURES if s["discoverable"]]})
    write_json(DATA / "tags/worldgen/structure/other_mod_places.json",
               {"values": [{"id": i, "required": False} for i in other_places()]})
    for kind, vanilla in KINDS.items():
        write_json(DATA / f"tags/worldgen/structure/{kind}.json",
                   {"values": [f"minecraft:{i}" for i in vanilla]
                    + [f"bobquest:{s['name']}" for s in STRUCTURES if s.get("kind") == kind]
                    + [{"id": i, "required": False} for kinds in OTHER_MODS.values() for i in kinds.get(kind, {})]})


def write_lang():
    path = ROOT / "src/main/resources/assets/bobquest/lang/en_us.json"
    lang = json.loads(path.read_text(encoding="utf-8"))
    others = {"place." + i.replace(":", "."): title for i, title in other_places().items()}
    ours = ("place.bobquest.", *{k.rsplit(".", 1)[0] + "." for k in others})
    lang = {k: v for k, v in lang.items() if not k.startswith(ours)}
    for s in STRUCTURES:
        lang[f"place.bobquest.{s['name']}"] = s["title"]
    lang.update(others)
    path.write_text(json.dumps(lang, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


GUIDE = """# Structures

Structures come two ways. **Generated buildings** are made by code from a seed, so every copy is
different and fits its own ground; see the next section. **Saved builds** are made in-game with a
structure block, for one-off landmarks. Either way, world generation re-materials them for the
biome and weathers each copy by a different amount. This file is generated by `tools/structures.py`.

## Generated buildings

`/bobquest generate <type> [seed] [weathering]` (operators) builds one a few blocks in front of you,
its door facing you. The same seed always gives the same building, so a good or broken one can be
shared by its seed; the chat message has a clickable command to build it again. Weathering runs from
0 (new) to 1; above 0.5 the top of the building also collapses into a ruin. Each building:

- clears trees and hills in its way, and stands on a footing that reaches down to the ground on a slope;
- picks its materials from oak and cobblestone or stone bricks (plus plaster, mud brick and darker
  roof woods), so the biome palettes below re-material it like a saved build;
- places furniture only where every piece can still be reached from the door, and fills empty
  chests and barrels from its loot table.

GENERATED_TABLE
In world generation, a place made of a generated building (such as the Abandoned Homestead below) picks a building type, seed, facing and weathering for each copy, then checks the
ground under the footprint: if it rises or falls more than the place's `max_slope`, or any of it is
water, that copy is skipped. The building is built chunk by chunk as the world generates, with its
door at ground level. Each place can also keep a distance from vanilla villages (its exclusion zone).
`/place structure bobquest:<name>` places one where you stand, `/locate structure bobquest:<name>`
finds the nearest.

## Towns

`/bobquest town [seed] [weathering]` (operators) lays out a whole town on the ground in front of
you and builds it; the chat message lists its buildings and has a command to build it again. In
world generation the Abandoned Hamlet is a town. A town is planned in this order:

1. **The square**: 9 by 9, paved with cobblestone and stone bricks, a lamp post at each corner and
   a well in the middle. The ground there must be dry and level within 2 blocks, or no town
   generates at that spot.
2. **Roads**: two to four, three blocks wide, run out from the square's sides, and long ones may
   grow a side road. Roads follow the ground; one stops where it would climb more than a block in
   a step, reach water, or run into something. Over water a road cell becomes planks.
3. **Lots**: every spot beside a road or the square is a slot, nearest the square first. Each
   building has a **role**: the first slots go to a tavern (a longhouse) and a smithy (a cottage
   for now), the rest to homes (cottages and houses), with fields further out and sometimes a
   lookout tower at the end of the longest road. A building takes a slot only if it misses the
   roads, keeps a block from other buildings, stands on dry ground within the town's `max_slope`,
   and its door is within a block of the road's height. Its front door faces the road.

Each building's weathering varies a little round the town's, so a town at the top of its range
has some ruins. A weathered town also has grass breaking through its roads. Rooms for each role
(the smithy's forge, the tavern's tables) come next.

## Saved builds

### Building one

1. In a creative world, build with **oak** (logs, planks, stairs, slabs, fences, doors) and
   **cobblestone** or **stone bricks**. These are the neutral materials the biome palettes swap:
   a build turns spruce in taigas and snow, sandstone in deserts, jungle wood in jungles, and so on.
   Other blocks stay as built.
2. Leave chests and barrels **empty**. Each structure fills empty containers from its loot table, and
   coins are added on top. A container you fill by hand keeps what you put in it.
3. Glass, glass panes, torches and lanterns may be missing in weathered copies, and stone may turn
   mossy or cracked. Build the intact version; weathering does the rest.
4. Fill any space that should stay empty (rooms, doorways) with air as part of the save, and use
   **structure void** for space that should keep the terrain.
5. Place a **structure block** in Save mode, name it `bobquest:<name>` (for example
   `bobquest:old_mill`), size it to the build, and press Save. Keep the build's floor at the bottom
   of the box: the bottom layer sits at ground level.
6. The file appears in `saves/<world>/generated/bobquest/structures/<name>.nbt`. Send it to Claude
   (or drop it into `src/main/resources/data/bobquest/structure/`) with a name for the place, which
   biomes it belongs in, and how rare it should be.

For the starter tavern, also place a structure block in **Data** mode with the name `spawn` on
the floor where players should appear (it isn't placed in the world). Keep the build under about
15 by 15 blocks, since the ground around it is cleared and levelled.

### Places made of several pieces

A structure can also be several saved builds joined at **jigsaw blocks**, using `pools` in
`tools/structures.py` (the script checks every jigsaw's pool and target names). Towns don't work
this way any more: they are laid out by code, see Towns above.

### Trying one out

- `/place structure bobquest:<name>` places a copy where you stand, palette, weathering and loot
  included. `/place template bobquest:<name>` places the raw build.
- `/locate structure bobquest:<name>` finds the nearest generated copy.

## Biome palettes

| Biomes | Swaps |
|---|---|
"""


def write_doc():
    table = "| Type | Loot | What it is |\n|---|---|---|\n" + "".join(
        f"| `{g['name']}` | " + (f"`{g['loot']}`" if g["loot"] else "none") + f" | {g['about']} |\n" for g in GENERATED)
    lines = [GUIDE.replace("GENERATED_TABLE", table)]
    for biomes, swaps in PALETTES:
        lines.append(f"| `{biomes}` | " + ", ".join(f"{a} → {b}" for a, b in swaps.items()) + " |\n")
    lines.append("\n## Structures\n\n")
    lines.append("| Place | Builds | Biomes | Spacing (chunks) | Weathering | Loot | Keeps away from | Status |\n")
    lines.append("|---|---|---|---|---|---|---|---|\n")
    for s in STRUCTURES:
        pieces = "town: square, roads, buildings by role" if s.get("town") \
            else ("generated: " + ", ".join(f"`{k}`" for k, _ in s["buildings"])) if generated(s) \
            else ", ".join(f"`{p}`" for p in templates(s))
        weathering = f"{s['weathering'][0]:.0%}–{s['weathering'][1]:.0%}" if s["weathering"] else "none"
        loot = f"`{s['loot']}`" if s["loot"] else "none"
        away = f"`{s['exclusion'][0]}` by {s['exclusion'][1]} chunks" if "exclusion" in s else "—"
        status = "generated town" if s.get("town") else "generated" if generated(s) else "placeholder build" if s["placeholder"] else "built by the group"
        biomes = ", ".join(f"`{b}`" for b in s["biomes"]) if isinstance(s["biomes"], list) else f"`{s['biomes']}`"
        spacing = f"{s['spacing']} (min {s['separation']})" if s.get("wild", True) else "no longer generates"
        lines.append(f"| {s['title']} | {pieces} | {biomes} | {spacing} | "
                     f"{weathering} | {loot} | {away} | {status} |\n")
    lines.append("\n## Special builds\n\nThese are placed by the mod's code rather than spread by world generation.\n\n")
    lines.append("| Build | File | Where | Loot | Status |\n|---|---|---|---|---|\n")
    for s in SPECIAL:
        pieces = ", ".join(f"`{p}`" for p, _ in s["pieces"])
        status = "placeholder build" if s["placeholder"] else "built by the group"
        lines.append(f"| {s['title']} | {pieces} | {s['where']} | `{s['loot']}` | {status} |\n")
    lines.append("\n## Places from other mods\n\nBobquest needs Iron's Spells 'n Spellbooks; the others are optional. All are installed separately. With one installed, its places count as "
                 "discoveries under these names, and its chests get coins.\n\nThe kinds are structure tags (`#bobquest:dungeons` and so on), which also hold vanilla's and our own "
                 "places of that kind.\n\n| Mod | Kind | Places |\n|---|---|---|\n")
    for mod, kinds in OTHER_MODS.items():
        for kind, places in kinds.items():
            lines.append(f"| {mod} | {f'`{kind}`' if kind else 'none'} | "
                         + ", ".join(f"{title} (`{i}`)" for i, title in places.items()) + " |\n")
    lines.append("\nSome of them, and any structure listed in a `data/<namespace>/encounter/` file, are also guarded: "
                 "see `src/main/java/dev/bobquest/encounter/CLAUDE.md` for the file format.\n")
    (ROOT / "docs/STRUCTURES.md").write_text("".join(lines), encoding="utf-8")


if __name__ == "__main__":
    check()
    write_worldgen()
    write_lang()
    write_doc()
    print(f"Generated worldgen files for {len(STRUCTURES)} structure(s), place names and docs/STRUCTURES.md")
