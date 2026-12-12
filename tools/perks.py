r"""
Single source of truth for every perk tree.

Run from the repo root after editing:   python tools/perks.py

It regenerates:
  src/main/java/dev/bobquest/perk/PerkList.java   (perk ids, slots, active flags)
  src/main/resources/assets/bobquest/lang/en_us.json  (perk names and descriptions, merged in)
  docs/PERKS.md                                    (the readable list)

Every tree has the same simplified-web shape:

                 CAP (50)
                /        \
         A3 (30)          B3 (30)
         /     \          /     \
   A2 (20)      MID (20)       B2 (20)
         \     /     \         /
         A1 (10)       B1 (10)
                \      /
                ROOT (0)

A perk can be taken once you have its skill level and ANY ONE connected perk below it.
"active": True means the perk's effect is built. Capstones all give +25% XP in their skill.
"""
import json
import pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent

SLOTS = ["ROOT", "A1", "B1", "A2", "MID", "B2", "A3", "B3", "CAP"]
LEVELS = {"ROOT": 0, "A1": 10, "B1": 10, "A2": 20, "MID": 20, "B2": 20, "A3": 30, "B3": 30, "CAP": 50}
PARENTS = {"ROOT": [], "A1": ["ROOT"], "B1": ["ROOT"], "A2": ["A1"], "MID": ["A1", "B1"], "B2": ["B1"],
           "A3": ["A2", "MID"], "B3": ["MID", "B2"], "CAP": ["A3", "B3"]}

# skill -> (side A name, side B name, [ (slot, key, name, description, active) x 9 ])
TREES = {
    "blades": ("Duelist", "Bladestorm", [
        ("ROOT", "keen_edge", "Keen Edge", "Swords deal 5% more damage.", True),
        ("A1", "precise_strikes", "Precise Strikes", "Critical hits with swords deal 25% more damage.", True),
        ("B1", "wide_sweep", "Wide Sweep", "Sweep attacks reach 1 block farther.", True),
        ("A2", "bleed", "Bleed", "Sword crits make the target bleed for 1 damage a second for 3 seconds.", True),
        ("MID", "quick_draw", "Quick Draw", "Swords attack 10% faster.", True),
        ("B2", "whirlwind", "Whirlwind", "Sweep attacks deal full damage to every target.", True),
        ("A3", "executioner", "Executioner", "Swords deal 50% more damage to targets below 25% health.", True),
        ("B3", "momentum", "Momentum", "Each kill gives +10% sword damage for 5 seconds, stacking 3 times.", True),
        ("CAP", "blade_master", "Blade Master", "+25% Blades XP, and sword hits ignore 25% of armor.", True),
    ]),
    "axes": ("Breaker", "Berserker", [
        ("ROOT", "heavy_blows", "Heavy Blows", "Axes deal 5% more damage.", True),
        ("A1", "shield_breaker", "Shield Breaker", "Axe hits always disable shields, for 2 seconds longer.", True),
        ("B1", "cleave", "Cleave", "Axe hits deal 30% damage to one other nearby enemy.", True),
        ("A2", "armor_crusher", "Armor Crusher", "Axe hits lower the target's armor by 2 for 5 seconds.", True),
        ("MID", "brute_force", "Brute Force", "Axe hits knock enemies back farther.", True),
        ("B2", "berserk", "Berserk", "Axes deal 20% more damage while you are below half health.", True),
        ("A3", "sunder", "Sunder", "Critical axe hits ignore armor.", True),
        ("B3", "bloodlust", "Bloodlust", "Axe kills heal you for 2 hearts.", True),
        ("CAP", "headsman", "Headsman", "+25% Axes XP, and axe kills sometimes drop the mob's head.", True),
    ]),
    "archery": ("Sniper", "Ranger", [
        ("ROOT", "steady_aim", "Steady Aim", "Arrows deal 5% more damage.", True),
        ("A1", "eagle_eye", "Eagle Eye", "Sneaking while drawing a bow zooms in.", True),
        ("B1", "fletcher", "Fletcher", "25% chance not to use up an arrow.", True),
        ("A2", "long_shot", "Long Shot", "Arrows deal more damage the farther they fly.", True),
        ("MID", "quick_nock", "Quick Nock", "Draw bows 20% faster.", True),
        ("B2", "recovery", "Recovery", "Arrows that hit a mob drop back half the time.", True),
        ("A3", "headshot", "Headshot", "Arrows that hit the head deal 50% more damage.", True),
        ("B3", "volley", "Volley", "10% chance a bow shot fires two extra arrows.", True),
        ("CAP", "deadeye", "Deadeye", "+25% Archery XP, and fully drawn arrows pierce one target.", True),
    ]),
    "defense": ("Shieldwall", "Juggernaut", [
        ("ROOT", "toughened", "Toughened", "+1 armor.", True),
        ("A1", "shield_bash", "Shield Bash", "Blocking a melee hit with your shield shoves the attacker away.", True),
        ("B1", "thick_skin", "Thick Skin", "Take 10% less damage while wearing a full set of armor.", True),
        ("A2", "reflect", "Reflect", "Blocking an arrow sends it back.", True),
        ("MID", "second_wind", "Second Wind", "Dropping below 30% health gives Regeneration for 5 seconds. Once a minute.", True),
        ("B2", "unshakable", "Unshakable", "50% knockback resistance.", True),
        ("A3", "bulwark", "Bulwark", "Blocking stops all explosion damage.", True),
        ("B3", "armor_care", "Armor Care", "Your armor wears out half as fast.", True),
        ("CAP", "last_stand", "Last Stand", "+25% Defense XP, and once every 5 minutes a killing blow leaves you at 1 heart.", True),
    ]),
    "mining": ("Prospector", "Excavator", [
        ("ROOT", "miners_instinct", "Miner's Instinct", "Mine stone and ores 10% faster.", True),
        ("A1", "prospector", "Prospector", "Mining an ore sends sparks toward the nearest other ore within 8 blocks.", True),
        ("B1", "excavator", "Excavator", "Pickaxes dig stone and ores 25% faster.", True),
        ("A2", "double_ore", "Double Ore", "20% chance for ores to drop double.", True),
        ("MID", "spelunker", "Spelunker", "Night vision while underground, and half fall damage.", True),
        ("B2", "vein_miner", "Vein Miner", "Sneak while mining an ore to mine the whole vein (up to 24 more).", True),
        ("A3", "gem_finder", "Gem Finder", "Mining stone has a 1% chance to turn up a gem.", True),
        ("B3", "wide_dig", "Wide Dig", "Sneak while mining stone to dig a 3x3 area.", True),
        ("CAP", "heart_of_the_mountain", "Heart of the Mountain", "+25% Mining XP, and 25% of ore drops come out already smelted.", True),
    ]),
    "woodcutting": ("Forester", "Lumberjack", [
        ("ROOT", "timber", "Timber", "Chopping a tree's log with an axe fells the whole tree. Sneak to chop just one.", True),
        ("A1", "replanter", "Replanter", "Chopping the bottom log of a tree plants a sapling in its place.", True),
        ("B1", "sharp_axe", "Sharp Axe", "Axes chop logs 25% faster.", True),
        ("A2", "forager", "Forager", "Leaves you break drop more apples and sticks.", True),
        ("MID", "double_logs", "Double Logs", "20% chance for logs to drop double.", True),
        ("B2", "lumberjacks_instinct", "Lumberjack's Instinct", "Chop logs 15% faster.", True),
        ("A3", "arborist", "Arborist", "Use an empty hand on a sapling to make it grow, at a small hunger cost.", True),
        ("B3", "clean_cut", "Clean Cut", "Felled trees drop their leaves too.", True),
        ("CAP", "heart_of_the_forest", "Heart of the Forest", "+25% Woodcutting XP.", True),
    ]),
    "farming": ("Grower", "Rancher", [
        ("ROOT", "farmhand", "Farmhand", "10% chance for harvested crops to drop an extra item.", True),
        ("A1", "replant", "Replant", "Harvesting a grown crop with a hoe replants it.", True),
        ("B1", "animal_handler", "Animal Handler", "Animals can breed again twice as soon.", True),
        ("A2", "bountiful_harvest", "Bountiful Harvest", "30% chance for crops to drop double.", True),
        ("MID", "scythe", "Scythe", "Hoes harvest a 3x3 area of grown crops.", True),
        ("B2", "twins", "Twins", "20% chance for breeding to make twins.", True),
        ("A3", "golden_harvest", "Golden Harvest", "Rare chance for carrots and apples to come out golden.", True),
        ("B3", "rancher", "Rancher", "Animals drop one more meat or leather.", True),
        ("CAP", "master_farmer", "Master Farmer", "+25% Farming XP, and you never trample farmland.", True),
    ]),
    "fishing": ("Treasure Hunter", "Angler", [
        ("ROOT", "patient_angler", "Patient Angler", "Fish bite 10% sooner.", True),
        ("A1", "treasure_sense", "Treasure Sense", "Better chance of treasure catches.", True),
        ("B1", "big_catch", "Big Catch", "20% chance to catch two fish.", True),
        ("A2", "sunken_relics", "Sunken Relics", "Enchanted books turn up more often.", True),
        ("MID", "deep_waters", "Deep Waters", "Fish bite much sooner at night and in the rain.", True),
        ("B2", "hot_catch", "Hot Catch", "30% chance fish come out already cooked.", True),
        ("A3", "lucky_line", "Lucky Line", "Counts as one extra level of Luck of the Sea.", True),
        ("B3", "netcaster", "Netcaster", "Chance to catch up to three fish at once.", True),
        ("CAP", "old_salt", "Old Salt", "+25% Fishing XP, and a rare chance to reel in a Heart of the Sea.", True),
    ]),
    "smithing": ("Armorsmith", "Weaponsmith", [
        ("ROOT", "apprentice_smith", "Apprentice Smith", "Gear you craft can come out Fine quality.", True),
        ("A1", "armorsmith", "Armorsmith", "Armor you craft gets +1 armor.", True),
        ("B1", "weaponsmith", "Weaponsmith", "Weapons you craft deal more damage.", True),
        ("A2", "reinforced", "Reinforced", "Gear you craft lasts 25% longer.", True),
        ("MID", "thrifty_repairs", "Thrifty Repairs", "Anvil repairs cost 30% fewer levels.", True),
        ("B2", "balanced", "Balanced", "Weapons you craft attack faster.", True),
        ("A3", "masterwork_armor", "Masterwork Armor", "Armor you craft can come out Superior quality.", True),
        ("B3", "masterwork_weapons", "Masterwork Weapons", "Weapons you craft can come out Superior quality.", True),
        ("CAP", "legendary_smith", "Legendary Smith", "+25% Smithing XP, and your crafted gear can reach Legendary quality.", True),
    ]),
    "enchanting": ("Arcanist", "Scholar", [
        ("ROOT", "attuned", "Attuned", "The enchanting table offers slightly stronger enchantments.", True),
        ("A1", "empower", "Empower", "10% chance an enchantment comes out one level higher.", True),
        ("B1", "thrifty_enchanter", "Thrifty Enchanter", "Enchanting costs one less lapis.", True),
        ("A2", "extra_enchant", "Extra Enchant", "Better chance of getting an extra enchantment.", True),
        ("MID", "disenchanter", "Disenchanter", "The grindstone gives back more XP.", True),
        ("B2", "bookworm", "Bookworm", "Enchanted books in loot are higher level.", True),
        ("A3", "overcharge", "Overcharge", "Anvils can push an enchantment one level past its normal max.", True),
        ("B3", "frugal_anvil", "Frugal Anvil", "Anvils say \"Too Expensive\" much later.", True),
        ("CAP", "archmage", "Archmage", "+25% Enchanting XP, and enchanting is free 10% of the time.", True),
    ]),
    "alchemy": ("Brewer", "Herbalist", [
        ("ROOT", "keen_palate", "Keen Palate", "Unknown ingredients show whether their effect is helpful or harmful.", True),
        ("A1", "potent", "Potent", "Potions you brew last 25% longer.", True),
        ("B1", "gatherer", "Gatherer", "Alchemy ingredients you pick sometimes drop double.", True),
        ("A2", "concentrate", "Concentrate", "Potions you brew are sometimes one level stronger.", True),
        ("MID", "experimenter", "Experimenter", "Brewing with an unknown ingredient teaches you its effect.", True),
        ("B2", "splash_expert", "Splash Expert", "Your splash and lingering potions cover a bigger area.", True),
        ("A3", "purity", "Purity", "Helpful potions you brew lose any harmful effects.", True),
        ("B3", "toxicology", "Toxicology", "Harmful effects in potions you brew last 50% longer.", True),
        ("CAP", "grand_alchemist", "Grand Alchemist", "+25% Alchemy XP, and brewed potions sometimes come out doubled.", True),
    ]),
    "cooking": ("Chef", "Provisioner", [
        ("ROOT", "home_cook", "Home Cook", "Meal buffs last 10% longer.", True),
        ("A1", "gourmet", "Gourmet", "Meal buffs are one level stronger.", True),
        ("B1", "preserver", "Preserver", "Food fills you up 20% more.", True),
        ("A2", "feast", "Feast", "Meals you eat also buff party members within 8 blocks.", True),
        ("MID", "sous_chef", "Sous Chef", "Cooking pots you fill cook twice as fast.", True),
        ("B2", "iron_stomach", "Iron Stomach", "Raw and rotten food can't make you sick.", True),
        ("A3", "signature_dish", "Signature Dish", "The buff from your most-cooked meal lasts until you die.", True),
        ("B3", "trail_rations", "Trail Rations", "You get hungry 15% slower.", True),
        ("CAP", "master_chef", "Master Chef", "+25% Cooking XP, and you can have two meal buffs at once.", True),
    ]),
    "sorcery": ("Destroyer", "Channeler", [
        ("ROOT", "kindled", "Kindled", "Spells deal 5% more damage.", True),
        ("A1", "opening_salvo", "Opening Salvo", "Spells deal 25% more damage to unhurt targets.", True),
        ("B1", "deep_reserves", "Deep Reserves", "+30 max mana.", True),
        ("A2", "wild_surge", "Wild Surge", "10% chance for a spell hit to deal 50% more damage.", True),
        ("MID", "swift_words", "Swift Words", "Cast spells 15% faster.", True),
        ("B2", "mana_siphon", "Mana Siphon", "Spell kills give back 15 mana.", True),
        ("A3", "volatile", "Volatile", "Mobs your spells kill burst, dealing 4 damage to enemies within 3 blocks.", True),
        ("B3", "steady_flow", "Steady Flow", "Spells recover 15% sooner.", True),
        ("CAP", "grand_sorcerer", "Grand Sorcerer", "+25% Sorcery XP, and your spells are cast one level higher at no extra mana.", True),
    ]),
    "mending": ("Healer", "Warden", [
        ("ROOT", "gentle_hands", "Gentle Hands", "Healing spells heal 10% more.", True),
        ("A1", "triage", "Triage", "Healing spells heal 30% more on anyone below half health.", True),
        ("B1", "strong_barriers", "Strong Barriers", "Shield, Fortify and Oakskin work as if two levels higher, for the same mana.", True),
        ("A2", "lasting_care", "Lasting Care", "Healing spells also give Regeneration for 5 seconds.", True),
        ("MID", "shared_relief", "Shared Relief", "Healing yourself also heals party members within 8 blocks for half as much.", True),
        ("B2", "loyal_companions", "Loyal Companions", "Your summoned creatures have 25% more health and deal 25% more damage.", True),
        ("A3", "overflow", "Overflow", "Healing past full health becomes 2 golden hearts for 30 seconds.", True),
        ("B3", "life_bond", "Life Bond", "You are healed for 15% of the damage your summoned creatures deal.", True),
        ("CAP", "lifekeeper", "Lifekeeper", "+25% Mending XP, and once every 5 minutes a party member within 16 blocks who would die is healed to 3 hearts instead.", True),
    ]),
}


def check():
    for skill, (_, _, perks) in TREES.items():
        slots = [p[0] for p in perks]
        assert slots == SLOTS, f"{skill}: slots must be in order {SLOTS}, got {slots}"
        keys = [p[1] for p in perks]
        assert len(set(keys)) == 9, f"{skill}: duplicate perk keys"


def java_const(skill, key):
    return f"{skill}_{key}".upper()


def write_java():
    lines = [
        "package dev.bobquest.perk;",
        "",
        "import java.util.List;",
        "",
        "import dev.bobquest.skill.Skill;",
        "",
        "/** GENERATED by tools/perks.py. Do not edit by hand: edit the table there and rerun it. */",
        "public final class PerkList {",
    ]
    for skill, (_, _, perks) in TREES.items():
        for slot, key, *_ in perks:
            lines.append(f'    public static final String {java_const(skill, key)} = "{skill}.{key}";')
    lines.append("")
    lines.append("    public static final List<Perk> ALL = List.of(")
    entries = []
    for skill, (_, _, perks) in TREES.items():
        for slot, key, _, _, active in perks:
            entries.append(f"            new Perk({java_const(skill, key)}, Skill.{skill.upper()}, PerkSlot.{slot}, {str(active).lower()})")
    lines.append(",\n".join(entries))
    lines.append("    );")
    lines.append("")
    lines.append("    private PerkList() {")
    lines.append("    }")
    lines.append("}")
    path = ROOT / "src/main/java/dev/bobquest/perk/PerkList.java"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


def write_lang():
    path = ROOT / "src/main/resources/assets/bobquest/lang/en_us.json"
    lang = json.loads(path.read_text(encoding="utf-8"))
    lang = {k: v for k, v in lang.items() if not k.startswith("perk.bobquest.") and not k.startswith("perk_side.bobquest.")}
    for skill, (side_a, side_b, perks) in TREES.items():
        lang[f"perk_side.bobquest.{skill}.a"] = side_a
        lang[f"perk_side.bobquest.{skill}.b"] = side_b
        for slot, key, name, desc, _ in perks:
            lang[f"perk.bobquest.{skill}.{key}"] = name
            lang[f"perk.bobquest.{skill}.{key}.desc"] = desc
    path.write_text(json.dumps(lang, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def write_doc():
    out = [
        "# Perk trees",
        "",
        "<!-- GENERATED by tools/perks.py. Edit the table there and rerun it. -->",
        "",
        "Every skill has 9 perks in the same web. Each perk costs 1 perk point, and you earn 1 point for every 10 levels in any skill.",
        "You can take a perk once you have its skill level and any one connected perk below it.",
        "",
        "```",
        "                 Capstone (50)",
        "                /             \\",
        "        A3 (30)                 B3 (30)",
        "        /      \\               /       \\",
        "  A2 (20)       Middle (20)            B2 (20)",
        "        \\      /          \\           /",
        "        A1 (10)              B1 (10)",
        "               \\            /",
        "                  Root (0)",
        "```",
        "",
        "Active means the whole effect is built. Every capstone already gives its +25% skill XP, even where its other effect is not built yet.",
        "",
    ]
    names = {"ROOT": "Root", "A1": "A1", "B1": "B1", "A2": "A2", "MID": "Middle", "B2": "B2", "A3": "A3", "B3": "B3", "CAP": "Capstone"}
    for skill, (side_a, side_b, perks) in TREES.items():
        out.append(f"## {skill.capitalize()}")
        out.append("")
        out.append(f"Side A: **{side_a}**. Side B: **{side_b}**.")
        out.append("")
        out.append("| Slot | Level | Perk | Unlocked from | Effect | Active |")
        out.append("| --- | --- | --- | --- | --- | --- |")
        by_slot = {p[0]: p for p in perks}
        for slot, key, name, desc, active in perks:
            parents = " or ".join(by_slot[p][2] for p in PARENTS[slot]) or "(start)"
            out.append(f"| {names[slot]} | {LEVELS[slot]} | {name} | {parents} | {desc} | {'Yes' if active else 'Not yet'} |")
        out.append("")
    path = ROOT / "docs/PERKS.md"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text("\n".join(out), encoding="utf-8")


if __name__ == "__main__":
    check()
    write_java()
    write_lang()
    write_doc()
    print("Generated PerkList.java, en_us.json perk entries and docs/PERKS.md")
