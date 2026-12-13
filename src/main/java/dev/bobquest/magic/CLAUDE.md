# Notes for `magic/`

Spells come from Iron's Spells 'n Spellbooks (`irons_spellbooks`), a required mod (the user's choice, 2026-12-12). Bobquest adds the fit: party safety, places, loot, the Sorcery and Mending skills, and wands. Its license allows add-ons but no use of its art. Versions are in `gradle.properties`, and the same ones are linked in `docs/INSTALL.md`: change both together.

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

## Wands

`WandItem` casts, `Wands` lists them and has the events, tests are in `WandTests`. Decided by the user (2026-12-13): Firebolt, Icicle and Heal (yourself) first; 20% weaker than a book at the same mana and cooldown; 250 casts, mended with Arcane Essence; from loot and crafting, with qualities and one bonus on Superior finds.

- **No Iron's components on purpose.** `casting_implement` makes right-click cast the spell selected on the wheel (shared kill XP also takes it to mean a staff). `ISpellContainer` would let the arcane anvil swap the spell. The spell belongs to the item instead.
- **Casts use `CastSource.SPELLBOOK`:** scrolls are free, and whether `SWORD` costs mana is a server setting. A wand's cast is told from a book's by `MagicData.getPlayerCastingItem()`, which is empty for a book.
- **Power** is a `SPELL_POWER` modifier added in `SpellOnCastEvent` and removed at the end of the tick. On the item it would change a book's spells too. So it only suits spells that settle their damage when cast: check before adding a continuous, recast or held (`CastType.LONG`) one. A held spell also needs a use duration, or Iron's finishes it at once.
- **Thrift** lowers what is taken, but Iron's still asks for the full cost before starting.
- Each wand also shows its spell's cooldown as a vanilla item cooldown (`SpellCooldownAddedEvent.Post`).
- Tests that check mana or cooldowns need `MockPlayers.join(helper, false)`: Iron's goes by `isCreative()`, where casting is free.
- A new wand needs: a line in `Wands.register`, a grid in `tools/wands.py` (draws textures, writes models), a name, a recipe, the `bobquest:wands` item tag (loot and enchanting read it) and `kits/wands`.

Also good to know:

- GeckoLib isn't on the compile classpath, so code can't name Iron's animated entities such as `SpectralHammer` as more than a mixin target; tests cast the spell instead.
