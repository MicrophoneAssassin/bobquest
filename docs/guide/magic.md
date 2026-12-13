# Magic

Spells come from [Iron's Spells 'n Spellbooks](https://modrinth.com/mod/irons-spells-n-spellbooks), which Bobquest needs (see the [install guide](../INSTALL.md)). Find scrolls, put them in a spellbook at an inscription table, pick a spell with the wheel (**R**) and cast it with **V**, or by right-clicking with a wand or staff. Spells use mana, which comes back by itself.

Everyone starts with a **Mage's Pack**: a spellbook (already worn) with Firebolt, Icicle and Heal in it and room for two more spells, and a Fire Wand. Each player gets one the first time they log in, also in worlds from before this; the `starterMagic` config option turns it off.

What Bobquest changes:

- Party members' harmful spells don't hurt, push or curse each other. Healing circles work on everyone.
- Iron's places count as discoveries. Their chests get Bobquest coins, gear qualities and extra loot; their barrels, which are mostly bookshelves, don't.
- Scrolls and other magic finds also turn up in Bobquest's ruins, bandit camps, alchemists' houses and stashes, and in the extra loot of dangerous places.
- Spells don't train Blades, Axes or Archery or set off those skills' perks, whatever you hold. They train two skills of their own, Sorcery (damage) and Mending (healing, protection and summons). Anyone can cast from the start; no level is needed.
- Digging spells can't change the castle, and give no Mining XP or perks, whatever you hold.
- Fighting a creature that a player summoned gives no XP.

### Spellbook, wand, staff

Your spellbook holds your spells. Better magic comes from what you hold in your main hand while casting them:

| | Power | Helps | Lasts |
| --- | --- | --- | --- |
| Spellbook | 100% | Every spell in it | Forever |
| Wand | 120% | Spells of its element | 250 casts |
| Staff | 140% | Every spell | 500 casts, or 1000 for the ice, pyrium and blood staffs and the lightning rod |

A wand or staff counts whether you cast by right-clicking or with **V**, and each spell it helps wears it by one. A wand does nothing for spells of other elements, and right-clicking only casts its own. Fine ones have 5% more power, Superior 10% and Legendary 15%, and they last longer. Staffs with an element give their own spells another 15%.

| Wand | Element | Made with |
| --- | --- | --- |
| Fire Wand | Fire | Blaze powder |
| Ice Wand | Ice | Packed ice |
| Healing Wand | Holy | Glistering melon slice |

Craft a wand from a stick (bottom left), Arcane Essence (middle), that item (top right) and two gold ingots (top middle and middle right), or find one in a stash or as the extra find in a dangerous place's chest. Mend it on an anvil with Arcane Essence.

The two plain staffs are made from a wand, any kind:

- **Graybeard's staff:** the wand in the middle, Arcane Essence on its four sides, an Arcane Ingot top right and a diamond bottom left.
- **Artificer's cane:** amethyst and crimson planks on top, crimson planks and the wand in the middle, crimson planks and an Arcane Ingot at the bottom.

The other staffs are made or found the way Iron's Spells has it. Mend staffs with Arcane Ingots. Unbreaking and the Reinforced perk make wands and staffs last longer, and both have their own found bonuses, Thrift and Quickening ([found gear](loot.md#found-gear)).
