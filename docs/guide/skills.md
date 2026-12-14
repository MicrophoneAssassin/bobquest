# Skills and perks

## Skills

14 skills level from 1 to 50 by doing: Blades, Axes, Archery, Defense, Mining, Woodcutting, Farming, Fishing, Smithing, Enchanting, Alchemy, Cooking, Sorcery and Mending. Mastering one takes about 20 hours of focused play (about 200,000 XP at about 10,000 XP an hour). Every 10 levels in any skill gives a perk point. There is no death penalty.

Press **K** (changeable in Controls, under Bobquest) to open the skills screen: every skill with its level, progress and perks. Click a skill to see its perk tree; hover a perk to see what it does and what it needs, and click a perk you can take twice to spend a point. Skills only earn XP in survival.

Every Bobquest screen also works without a mouse: move with the arrow keys and press Enter. That should let controller mods such as [Controlify](https://modrinth.com/mod/controlify) use them too (not tried with a controller yet); give the skills, party and journal keys a button, or put them on the radial menu, in its settings.

Where XP comes from:

| Skill | XP from |
| --- | --- |
| Blades, Axes | Melee damage with a sword or axe, plus a bonus for the kill based on the mob's health |
| Archery | Arrow and bow damage, plus a kill bonus |
| Defense | Damage from mobs that you block with a shield, absorb with armor or take |
| Mining, Woodcutting | Breaking natural blocks; values in `data/bobquest/data_maps/block/block_xp.json`, editable by datapack |
| Farming | Harvesting grown crops (even ones you planted), melons and pumpkins, and breeding animals |
| Fishing | Each catch: fish, treasure or junk |
| Smithing | Crafting gear (more for better materials), taking ingots from a furnace, anvil repairs, netherite upgrades and armor trims |
| Enchanting | The enchanting table (10 per level of the option you pick) and anvil jobs that change enchantments |
| Alchemy | Each potion you take out of a brewing stand (more for two-effect potions, plus a bonus the first time you brew each kind) and learning an ingredient's effect |
| Cooking | Meals from the cooking pot (XP set per recipe, plus a bonus the first time you cook each meal) and food taken out of a furnace or smoker |
| Sorcery | Damage from your spells, plus a kill bonus |
| Mending | Health your healing spells give back to players (yourself included), mob damage stopped by your Shield, Fortify and Oakskin, and half the usual combat XP for what your summoned creatures hurt and kill |

Paid [bounty board jobs](exploring.md#bounty-boards) give skill XP too.

Blocks placed by players or made by lava and water give no XP, mobs from spawners give a quarter, and creative mode gives none.

## Perks

Each skill has a tree of 9 perks. You earn 1 perk point for every 10 levels in any skill. A perk needs its skill level and any one connected perk below it. Every capstone gives +25% XP in its skill. All 126 perks work. Crafted gear can roll Fine, Superior or Legendary quality with Smithing perks. The full list is in [docs/PERKS.md](../PERKS.md).

Spend points in the perk tree on the skills screen (K), or with `/bobquest perk tree <skill>` in chat.

Some perks change parts of vanilla that NeoForge has no hook for (anvil costs and limits, the enchanting table, the smithing table), using mixins in `src/main/java/dev/bobquest/mixin`.

## Alchemy

24 plants and mob drops are alchemy ingredients, each with one hidden effect: flowers, mushrooms, berries, nether fungi, kelp, ink sacs, slime balls and more. Eat one (right-click the air, or eat it normally if it is food) to learn its effect, which then shows in its tooltip. The full table is in `data/bobquest/data_maps/item/ingredient.json` and can be changed by datapack.

Ingredient potions brew in the vanilla brewing stand:

- Water bottle + an ingredient makes a potion of its effect. No nether wart needed.
- Add a second ingredient with a different effect to get a potion with both.
- Redstone makes it last longer or glowstone makes it stronger (one of the two). Gunpowder and dragon's breath make splash and lingering potions.

Vanilla potions brew as before. Potion perks (longer, stronger, purer) apply when you take a potion out of the stand, once per potion.

## Cooking

The **cooking pot** is crafted from 7 copper ingots in a cauldron shape. Put it on heat (a lit campfire, fire, magma block or lava), right-click it with ingredients, and it cooks 2 servings of a meal in 10 seconds. Right-click with an empty hand to take the meal; sneak and right-click to take the last ingredient back.

| Meal | Ingredients | Buff |
| --- | --- | --- |
| Hearty Stew | Raw beef, potato, carrot | Health Boost, 8 min |
| Miner's Broth | Raw mutton, potato, brown mushroom | Haste, 8 min |
| Seaside Chowder | Raw fish, potato, kelp | Luck, 8 min |
| Hunter's Ragout | Raw rabbit, carrot, sweet berries | Speed, 8 min |
| Forager's Salad | Sweet berries, beetroot, dandelion | Regeneration, 90 s |
| Spiced Pork | Raw porkchop, beetroot, sugar | Strength, 5 min |
| Honey Chicken | Raw chicken, honey bottle, wheat | Resistance, 5 min |
| Glowberry Porridge | Glow berries, wheat, egg | Night Vision, 8 min |
| Fireroot Chili | Crimson fungus, raw beef, beetroot | Fire Resistance, 8 min |
| Kelp Noodle Soup | Dried kelp, raw fish, egg | Water Breathing, 8 min |

Some vanilla foods give smaller buffs too: mushroom stew, beetroot soup, rabbit stew, pumpkin pie, cookies and cooked salmon. You can have one meal buff at a time (two with Master Chef). A new one replaces the oldest. Recipes are in `data/bobquest/recipe/` and buffs in `data/bobquest/data_maps/item/meal_buff.json`, and both can be changed by datapack. The meal icons are placeholder art.
