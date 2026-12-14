# Notes for `gear/`

Gear found in generated chests and stashes, and the unique items in stashes and big dungeons. Artifacts are separate: see `artifact/` and `castle/CLAUDE.md`.

- `GearLootModifier`: global loot modifier over everything `CoinLootModifier.fillsChest` counts. NeoForge doesn't keep the order of loot modifiers, so loot that should get a quality has to be added in this one. Chances are in `data/bobquest/loot_modifiers/found_gear.json`: `superior_chance` times the danger level (`Regions.danger`), times `stash_factor` for `chests/stash_*`; `fine_chance` is flat. Kits (`kits/`) stay plain.
- `PlaceLoot`: extra loot by kind of place (the structure tags `dungeons`, `towers`, `ocean_structures`; settlements and taverns have none on purpose), the `places` list in the same JSON. It needs no code for another mod's places, only the tag. The tables `chests/place_near`, `place_mid` and `place_far` go one per danger level, like an encounter's, and give one find each (plus, with Modern Companions, sometimes a Summon Gem, so `GearTests` counts too many with that mod in). Rolled "raw", or the loot modifiers would run twice. Stashes are left out. No uniques here: trial chamber vaults roll their table every second for the item they display.
- `FoundGear`: `roll` picks plain, Fine or Superior; `makeSuperior` also writes the bonus (attribute modifier, lore line, custom data `bobquest_bonus`). Every Superior find has exactly one bonus, Fine has none, and Legendary is never found: the user's choice, so that smiths keep their own edge.
- `GearBonus`: the bonuses and what they fit. Attribute ones need no code; the others (`EMBERS`, `FROST`, `LEECHING`) are in `GearEvents`, which reads the weapon from `DamageSource.getWeaponItem` (the bow, for arrows). Wands and staffs have their own (`THRIFT`, `QUICKENING`), in `magic/Focuses`. Every kind of gear needs at least one bonus that fits; `GearTests` checks.
- Qualities themselves are `perk/SmithingPerks.Quality`; `applyQuality` gives one without a smith's perks.

## Uniques

- `Unique`: the twelve items, six of them armor (an enum; `create` makes the item, `ModBlocks` registers it). Plain vanilla item classes with diamond stats and a lore line; told apart by item, not by custom data. They have no quality or bonus: `FoundGear.isGear` is false for them and `SmithingPerks.onCrafted` skips them. No netherite upgrade.
- `UniqueEvents`: what the weapons and tools do, with their numbers; `UniqueArmorEvents` does the same for armor. Gossamer is in `mixin/PlayerMixin` (both sides, players move themselves).
- `UniqueArmorItem`: worn uniques. Their materials (`registry/ModArmorMaterials`) have diamond's stats and a vanilla armor texture marked as tinted; `client/ClientUniques` gives each item's fixed color. The trim is put on by `inventoryTick`, since trims come from data packs and don't exist when the item is made.
- `UniqueDrops.roll`: called by `EncounterService.openShare` when a share gets loot, not by the loot tables, since it has to know the player and the place. It goes in before the loot, which can fill every slot. The chance is 15% per danger level, up to 45%; `uniques` in an encounter's JSON are three times as likely. `ModAttachments.UNIQUES` remembers finds, so new ones come first (the user's choice). `refill/Tries` lowers the chance for a player's later turns at a place, to 0 once they found one there.
- `UniqueDrops.rollInDungeon`: called by `DungeonWarp` on the first main chest a player opens in a dungeon, with the same chances (both the user's choice, 2026-12-12). The chest is shared, so the item goes to the player's inventory. Each dungeon's favored uniques are in `DungeonWarp.DUNGEONS`.
- `tools/uniques.py` draws the textures from letter grids and writes the models. Never edit those by hand. `python tools/uniques.py out.png` also writes an enlarged picture to show the user; names after it pick which. Armor only has an inventory icon there.
- A new unique needs: the enum value, its effect, a grid in `tools/uniques.py`, name and `.desc` in the language file, item tags (`data/minecraft/tags/item/`, `data/c/tags/item/`), a place in an encounter or a dungeon, and the table in `docs/guide/loot.md`. Armor goes in the `enchantable/` tags and `c:armors`, not in `head_armor` and the like, which would let players change its trim.

## Quirks

- Armor keeps its own attributes in `Item.getDefaultAttributeModifiers`, not in the component, and they are ignored once the component has anything. Always add to `SmithingPerks.modifiers(stack)`. 0.1.0 and earlier didn't, so improved armor lost its armor points.
- `GearEvents.onAttributes` puts an improved item's own attributes back each time they are read. That repairs the old armor and makes netherite upgrades count, since the upgrade keeps the diamond item's stored ones. The stored `MAX_DAMAGE` is not adjusted: upgraded gear keeps its diamond durability.
- Attribute modifier ids carry the slot, or two pieces with the same bonus would not add up.
- The game only animates and zooms its own bow; `client/ClientUniques` does it for Longwatch.
- Knockback is applied after the damage events, and would undo Upheaval's throw; hence `PerkSupport.later`.
- Breaking a block and stepping into it in the same tick finds it dark: light updates a tick later. Only tests can be that fast.
- `LivingIncomingDamageEvent` comes before the shield and before the half second in which a hurt player can't be hurt again; Near Miss checks both, or it would be wasted.
- Lore is written as translatable text, so clients need the mod's language file.
