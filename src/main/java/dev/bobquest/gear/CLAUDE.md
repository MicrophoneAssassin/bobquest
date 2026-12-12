# Notes for `gear/`

Gear found in generated chests and stashes. Phase 6: uniques, then artifacts, come next.

- `GearLootModifier`: global loot modifier over every table `CoinLootModifier.isChest` counts. Chances are in `data/bobquest/loot_modifiers/found_gear.json`: `superior_chance` times `Coins.distanceFactor`, times `stash_factor` for `chests/stash_*`; `fine_chance` is flat. Kits (`kits/`) stay plain.
- `FoundGear`: `roll` picks plain, Fine or Superior; `makeSuperior` also writes the bonus (attribute modifier, lore line, custom data `bobquest_bonus`). Every Superior find has exactly one bonus, Fine has none, and Legendary is never found: the user's choice, so that smiths keep their own edge.
- `GearBonus`: the bonuses and what they fit. Attribute ones need no code; the others (`EMBERS`, `FROST`, `LEECHING`) are in `GearEvents`, which reads the weapon from `DamageSource.getWeaponItem` (the bow, for arrows). Every kind of gear needs at least one bonus that fits; `GearTests` checks.
- Qualities themselves are `perk/SmithingPerks.Quality`; `applyQuality` gives one without a smith's perks.

## Quirks

- Armor keeps its own attributes in `Item.getDefaultAttributeModifiers`, not in the component, and they are ignored once the component has anything. Always add to `SmithingPerks.modifiers(stack)`. 0.1.0 and earlier didn't, so improved armor lost its armor points.
- `GearEvents.onAttributes` puts an improved item's own attributes back each time they are read. That repairs the old armor and makes netherite upgrades count, since the upgrade keeps the diamond item's stored ones. The stored `MAX_DAMAGE` is not adjusted: upgraded gear keeps its diamond durability.
- Attribute modifier ids carry the slot, or two pieces with the same bonus would not add up.
- Lore is written as translatable text, so clients need the mod's language file.
