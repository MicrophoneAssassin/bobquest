# Notes for `magic/`

Spells come from Iron's Spells 'n Spellbooks (`irons_spellbooks`), a required mod (the user's choice, 2026-12-12). Bobquest adds the fit: party safety, places, loot, the Sorcery and Mending skills, wands, and the steps from book to wand to staff. Its license allows add-ons but no use of its art. Versions are in `gradle.properties`, and the same ones are linked in `docs/INSTALL.md`: change both together.

- `Spells.isSpell`: whether damage is from a spell. Many spells name the caster as the direct attacker, so anything that looks for a weapon (`SkillEvents.attacker`, `ArcheryPerks`, `GearEvents.weapon`) asks this first; otherwise casting with a sword in hand would train Blades.
- Party members' harmful spells pass each other by: `mixin/magic/DamageSourcesMixin` (the question most spells ask before they aim, push or curse), `AoeEntityMixin` (clouds and quakes), `AcidOrbMixin` (the splash asks nobody), and `Spells.onIncomingDamage` for the rest. Healing needs nothing: Iron's heals other players already. Vanilla weapons still hurt party members.
- `StarterMagic`: the Mage's Pack (`kits/mage` loot table), once per player at login, remembered in the persisted player tag. `TestingCommand.giveKit` puts the spellbook in its Curios slot, since a book in the inventory can't cast. Mock players don't get it at login.
- Only Iron's `api` package is promised to stay stable; the mixins reach outside it. If an update of Iron's stops the game from starting, look there first.
- Loot: Iron's adds scrolls to vanilla's, YUNG's and Structory's chests itself. `loot_modifiers/magic_*.json` use its `irons_spellbooks:append_loot` for ours, and the `place_*` tables have scrolls. `CoinLootModifier.fillsChest` leaves out Iron's barrels, which are its bookshelves (124 in the citadel's pieces).
- Towns and the castle: the digging spells fire `BreakEvent`, so protection, charters and waystones work. Fire and explosions only change blocks with Iron's `spellGriefing` setting, which is off by default; its black hole then moves blocks without any event.

## Sorcery and Mending

XP is in `skill/SkillEvents`, perks in `perk/SorceryPerks` and `perk/MendingPerks`, tests in `MagicSkillTests`. The user decided (2026-12-12): exactly two magic skills, no level needed to cast, and digging spells never train Mining.

- **Whose hit is it:** ask `Spells.isFromSummon` before `isSpell`. Bears, the undead and flying swords hit with a spell damage source in their summoner's name, which would look like Sorcery. `Spells.caster` does both. `SkillEvents.givesCombatXp` leaves out players, armor stands and players' summons; boss summons count.
- **Digging:** `TouchDigSpellMixin` and `SpectralHammerMixin` run those spells through `Spells.dig`, and `SkillEvents.onBreak` and `UniqueEvents.onBreak` stop at `Spells.isDigging()`. A new digging spell needs the same.
- **Healing:** `SpellHealEvent` comes before the heal and can't change it, so `MendingPerks.mend` heals only the extra, and counts XP on the total up to full health. `SpellOnCastEvent` fires every half second for continuous spells, so never give XP from it.
- **Raising a spell's level:** `SpellOnCastEvent.setSpellLevel`, after the mana cost is settled. Calling `onCast` directly (as `MagicTests.dig` does) skips it. Extra levels make Oakskin last longer, not stronger: its 20% is fixed in Iron's.
- **`Shields`:** who cast a protective spell. Fortify and Oakskin are matched to the cast of the same tick and only followed on players; the shield wall is no living thing, so `ShieldSpellMixin` writes its caster on it and `ShieldEntityMixin` reports hits.
- **Bursts (Volatile)** reuse the killing spell's damage source at the end of the tick, so they give Sorcery XP and spare the party, but set off no damage perks or further bursts.
- **Summons:** `SetSummonOwnerEvent` can fire twice for one creature (in its constructor and when it is set up).

## Book, wand, staff

Decided by the user (2026-12-13), replacing wands that were weaker than a book: the book never wears out; a wand casts any spell of its element picked from the book and is stronger; Iron's staffs help every spell, are the strongest, and wear out. New players get the book and a Fire Wand. Claude chose the numbers: power 120% and 140%, 250/500/1000 casts, +5% per quality, the staff recipes.

`WandItem` casts, `Wands` lists them, `Focuses` has what wands and staffs share (wear, Thrift, Quickening) and changes Iron's staffs. Tests are in `WandTests`.

- **Power is an attribute in the main hand**, as on Iron's staffs: the element's spell power on a wand, all spell power on a staff. So it also counts for the cast key, and for held, continuous and recast spells. Quality adds `smith_spell_power` (`SmithingPerks.apply`).
- **Staffs** get durability and power through `ModifyDefaultComponentsEvent`, for every `StaffItem`, so staffs people already have change too. `StaffItemMixin` lets an anvil mend them.
- **Wear** is in `SpellCooldownAddedEvent.Pre`, which comes once per spell; `SpellOnCastEvent` comes every half second for continuous ones. A cancelled charge has no cooldown, so no wear.
- **Thrift** lowers what is taken, but Iron's still asks for the full cost before starting.
- **No `casting_implement` on wands:** Iron's would then cast spells of other elements too, and show the wrong spell in the tooltip. `WandItem.use` does the same as Iron's handler, after checking the element. In the off hand a wand does nothing.
- `data/irons_spellbooks/recipe/` replaces Iron's recipes for the two plain staffs, which needed no wand. Ours win because the mod loads after Iron's.
- Tests that check mana or cooldowns need `MockPlayers.join(helper, false)`: Iron's goes by `isCreative()`, where casting is free. Held items only count after `player.doTick()`.
- A new wand needs: a line in `Wands.register`, a grid in `tools/wands.py` (draws textures, writes models), a name, a recipe, the `bobquest:wands` item tag (loot, enchanting and the staff recipes read it) and `kits/wands`.

Also good to know:

- GeckoLib isn't on the compile classpath, so code can't name Iron's animated entities such as `SpectralHammer` as more than a mixin target; tests cast the spell instead.
