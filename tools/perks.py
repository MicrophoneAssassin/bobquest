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
        ("ROOT", "keen_edge", "Keen Edge", "Swords deal 5% more damage.", False),
        ("A1", "precise_strikes", "Precise Strikes", "Critical hits with swords deal 25% more damage.", False),
        ("B1", "wide_sweep", "Wide Sweep", "Sweep attacks reach 1 block farther.", False),
        ("A2", "bleed", "Bleed", "Sword crits make the target bleed for 1 damage a second for 3 seconds.", False),
        ("MID", "quick_draw", "Quick Draw", "Swords attack 10% faster.", False),
        ("B2", "whirlwind", "Whirlwind", "Sweep attacks deal full damage to every target.", False),
        ("A3", "executioner", "Executioner", "Swords deal 50% more damage to targets below 25% health.", False),
        ("B3", "momentum", "Momentum", "Each kill gives +10% sword damage for 5 seconds, stacking 3 times.", False),
        ("CAP", "blade_master", "Blade Master", "+25% Blades XP, and sword hits ignore 25% of armor.", False),
    ]),
    "axes": ("Breaker", "Berserker", [
        ("ROOT", "heavy_blows", "Heavy Blows", "Axes deal 5% more damage.", False),
        ("A1", "shield_breaker", "Shield Breaker", "Axe hits always disable shields, for 2 seconds longer.", False),
        ("B1", "cleave", "Cleave", "Axe hits deal 30% damage to one other nearby enemy.", False),
        ("A2", "armor_crusher", "Armor Crusher", "Axe hits lower the target's armor by 2 for 5 seconds.", False),
        ("MID", "brute_force", "Brute Force", "Axe hits knock enemies back farther.", False),
        ("B2", "berserk", "Berserk", "Axes deal 20% more damage while you are below half health.", False),
        ("A3", "sunder", "Sunder", "Critical axe hits ignore armor.", False),
        ("B3", "bloodlust", "Bloodlust", "Axe kills heal you for 2 hearts.", False),
        ("CAP", "headsman", "Headsman", "+25% Axes XP, and axe kills sometimes drop the mob's head.", False),
    ]),
    "archery": ("Sniper", "Ranger", [
        ("ROOT", "steady_aim", "Steady Aim", "Arrows deal 5% more damage.", False),
        ("A1", "eagle_eye", "Eagle Eye", "Sneaking while drawing a bow zooms in.", False),
        ("B1", "fletcher", "Fletcher", "25% chance not to use up an arrow.", False),
        ("A2", "long_shot", "Long Shot", "Arrows deal more damage the farther they fly.", False),
        ("MID", "quick_nock", "Quick Nock", "Draw bows 20% faster.", False),
        ("B2", "recovery", "Recovery", "Arrows that hit a mob drop back half the time.", False),
        ("A3", "headshot", "Headshot", "Arrows that hit the head deal 50% more damage.", False),
        ("B3", "volley", "Volley", "10% chance a bow shot fires two extra arrows.", False),
        ("CAP", "deadeye", "Deadeye", "+25% Archery XP, and fully drawn arrows pierce one target.", False),
    ]),
    "defense": ("Shieldwall", "Juggernaut", [
        ("ROOT", "toughened", "Toughened", "+1 armor.", False),
        ("A1", "shield_bash", "Shield Bash", "Attacking with a raised shield pushes enemies away.", False),
        ("B1", "thick_skin", "Thick Skin", "Take 10% less damage while wearing a full set of armor.", False),
        ("A2", "reflect", "Reflect", "Blocking an arrow sends it back.", False),
        ("MID", "second_wind", "Second Wind", "Dropping below 30% health gives Regeneration for 5 seconds. Once a minute.", False),
        ("B2", "unshakable", "Unshakable", "50% knockback resistance.", False),
        ("A3", "bulwark", "Bulwark", "Blocking stops all explosion damage.", False),
        ("B3", "armor_care", "Armor Care", "Your armor wears out half as fast.", False),
        ("CAP", "last_stand", "Last Stand", "+25% Defense XP, and once every 5 minutes a killing blow leaves you at 1 heart.", False),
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
        ("ROOT", "lumberjacks_instinct", "Lumberjack's Instinct", "Chop logs 15% faster.", True),
        ("A1", "replanter", "Replanter", "Chopping the bottom log of a tree plants a sapling in its place.", True),
        ("B1", "sharp_axe", "Sharp Axe", "Axes chop logs 25% faster.", True),
        ("A2", "forager", "Forager", "Leaves you break drop more apples and sticks.", True),
        ("MID", "double_logs", "Double Logs", "20% chance for logs to drop double.", True),
        ("B2", "timber", "Timber", "Chopping a tree's log with an axe fells the whole tree. Sneak to chop just one.", True),
        ("A3", "arborist", "Arborist", "Use an empty hand on a sapling to make it grow, at a small hunger cost.", True),
        ("B3", "clean_cut", "Clean Cut", "Felled trees drop their leaves too.", True),
        ("CAP", "heart_of_the_forest", "Heart of the Forest", "+25% Woodcutting XP.", True),
    ]),
    "farming": ("Grower", "Rancher", [
        ("ROOT", "farmhand", "Farmhand", "10% chance for harvested crops to drop an extra item.", False),
        ("A1", "replant", "Replant", "Harvesting a grown crop with a hoe replants it.", False),
        ("B1", "animal_handler", "Animal Handler", "Animals can breed again twice as soon.", False),
        ("A2", "bountiful_harvest", "Bountiful Harvest", "30% chance for crops to drop double.", False),
        ("MID", "scythe", "Scythe", "Hoes harvest a 3x3 area of grown crops.", False),
        ("B2", "twins", "Twins", "20% chance for breeding to make twins.", False),
        ("A3", "golden_harvest", "Golden Harvest", "Rare chance for carrots and apples to come out golden.", False),
        ("B3", "rancher", "Rancher", "Animals drop one more meat or leather.", False),
        ("CAP", "master_farmer", "Master Farmer", "+25% Farming XP, and you never trample farmland.", False),
    ]),
    "fishing": ("Treasure Hunter", "Angler", [
        ("ROOT", "patient_angler", "Patient Angler", "Fish bite 10% sooner.", False),
        ("A1", "treasure_sense", "Treasure Sense", "Better chance of treasure catches.", False),
        ("B1", "big_catch", "Big Catch", "20% chance to catch two fish.", False),
        ("A2", "sunken_relics", "Sunken Relics", "Enchanted books turn up more often.", False),
        ("MID", "deep_waters", "Deep Waters", "Fish bite much sooner at night and in the rain.", False),
        ("B2", "hot_catch", "Hot Catch", "30% chance fish come out already cooked.", False),
        ("A3", "lucky_line", "Lucky Line", "Counts as one extra level of Luck of the Sea.", False),
        ("B3", "netcaster", "Netcaster", "Chance to catch up to three fish at once.", False),
        ("CAP", "old_salt", "Old Salt", "+25% Fishing XP, and a rare chance to reel in a Heart of the Sea.", False),
    ]),
    "smithing": ("Armorsmith", "Weaponsmith", [
        ("ROOT", "apprentice_smith", "Apprentice Smith", "Gear you craft can come out Fine quality.", False),
        ("A1", "armorsmith", "Armorsmith", "Armor you craft gets +1 armor.", False),
        ("B1", "weaponsmith", "Weaponsmith", "Weapons you craft deal more damage.", False),
        ("A2", "reinforced", "Reinforced", "Gear you craft lasts 25% longer.", False),
        ("MID", "thrifty_repairs", "Thrifty Repairs", "Anvil repairs cost 30% fewer levels.", False),
        ("B2", "balanced", "Balanced", "Weapons you craft attack faster.", False),
        ("A3", "masterwork_armor", "Masterwork Armor", "Armor you craft can come out Superior quality.", False),
        ("B3", "masterwork_weapons", "Masterwork Weapons", "Weapons you craft can come out Superior quality.", False),
        ("CAP", "legendary_smith", "Legendary Smith", "+25% Smithing XP, and your crafted gear can reach Legendary quality.", False),
    ]),
    "enchanting": ("Arcanist", "Scholar", [
        ("ROOT", "attuned", "Attuned", "The enchanting table offers slightly stronger enchantments.", False),
        ("A1", "empower", "Empower", "10% chance an enchantment comes out one level higher.", False),
        ("B1", "thrifty_enchanter", "Thrifty Enchanter", "Enchanting costs one less lapis.", False),
        ("A2", "extra_enchant", "Extra Enchant", "Better chance of getting an extra enchantment.", False),
        ("MID", "disenchanter", "Disenchanter", "The grindstone gives back more XP.", False),
        ("B2", "bookworm", "Bookworm", "Enchanted books in loot are higher level.", False),
        ("A3", "overcharge", "Overcharge", "Anvils can push an enchantment one level past its normal max.", False),
        ("B3", "frugal_anvil", "Frugal Anvil", "Anvils say \"Too Expensive\" much later.", False),
        ("CAP", "archmage", "Archmage", "+25% Enchanting XP, and enchanting is free 10% of the time.", False),
    ]),
    "alchemy": ("Brewer", "Herbalist", [
        ("ROOT", "keen_palate", "Keen Palate", "Eating an ingredient reveals one more of its effects.", False),
        ("A1", "potent", "Potent", "Your potions last 25% longer.", False),
        ("B1", "gatherer", "Gatherer", "Flowers and mushrooms you pick sometimes drop double.", False),
        ("A2", "concentrate", "Concentrate", "Your potions are sometimes one level stronger.", False),
        ("MID", "experimenter", "Experimenter", "Eating an ingredient reveals all of its effects.", False),
        ("B2", "splash_expert", "Splash Expert", "Splash and lingering potions cover a bigger area.", False),
        ("A3", "purity", "Purity", "Helpful potions you brew have no side effects.", False),
        ("B3", "toxicology", "Toxicology", "Harmful potions last longer on enemies.", False),
        ("CAP", "grand_alchemist", "Grand Alchemist", "+25% Alchemy XP, and brewing sometimes makes extra potions.", False),
    ]),
    "cooking": ("Chef", "Provisioner", [
        ("ROOT", "home_cook", "Home Cook", "Meal buffs last 10% longer.", False),
        ("A1", "gourmet", "Gourmet", "Meal buffs are one level stronger.", False),
        ("B1", "preserver", "Preserver", "Food fills you up 20% more.", False),
        ("A2", "feast", "Feast", "Meals also buff party members standing nearby.", False),
        ("MID", "sous_chef", "Sous Chef", "Cooking stations work twice as fast for you.", False),
        ("B2", "iron_stomach", "Iron Stomach", "Raw and rotten food can't make you sick.", False),
        ("A3", "signature_dish", "Signature Dish", "Your favorite meal's buff lasts until you die.", False),
        ("B3", "trail_rations", "Trail Rations", "You get hungry 15% slower.", False),
        ("CAP", "master_chef", "Master Chef", "+25% Cooking XP, and you can have two meal buffs at once.", False),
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
