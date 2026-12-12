# Notes for `magic/`

Spells come from Iron's Spells 'n Spellbooks (`irons_spellbooks`), a required mod (the user's choice, 2026-12-12). Bobquest adds the fit: party safety, places, loot, and later the Sorcery and Mending skills and wands. Its license allows add-ons but no use of its art. Versions are in `gradle.properties`, and the same ones are linked in `docs/INSTALL.md`: change both together.

- `Spells.isSpell`: whether damage is from a spell. Many spells name the caster as the direct attacker, so anything that looks for a weapon (`SkillEvents.attacker`, `ArcheryPerks`, `GearEvents.weapon`) asks this first; otherwise casting with a sword in hand would train Blades.
- Party members' harmful spells pass each other by: `mixin/magic/DamageSourcesMixin` (the question most spells ask before they aim, push or curse), `AoeEntityMixin` (clouds and quakes), `AcidOrbMixin` (the splash asks nobody), and `Spells.onIncomingDamage` for the rest. Healing needs nothing: Iron's heals other players already. Vanilla weapons still hurt party members.
- `StarterMagic`: the Mage's Pack (`kits/mage` loot table), once per player at login, remembered in the persisted player tag. `TestingCommand.giveKit` puts the spellbook in its Curios slot, since a book in the inventory can't cast. Mock players don't get it at login.
- Only Iron's `api` package is promised to stay stable; the mixins reach outside it. If an update of Iron's stops the game from starting, look there first.
- Loot: Iron's adds scrolls to vanilla's, YUNG's and Structory's chests itself. `loot_modifiers/magic_*.json` use its `irons_spellbooks:append_loot` for ours, and the `place_*` tables have scrolls. `CoinLootModifier.fillsChest` leaves out Iron's barrels, which are its bookshelves (124 in the citadel's pieces).
- Towns and the castle: the digging spells fire `BreakEvent`, so protection, charters and waystones work. Fire and explosions only change blocks with Iron's `spellGriefing` setting, which is off by default; its black hole then moves blocks without any event.

## For the skills

- `SpellOnCastEvent` fires every half second for continuous spells, and says nothing about a hit: give XP from damage (`SpellDamageEvent` or the damage events) and `SpellHealEvent`, whose amount isn't capped at the health missing.
- The digging spells also give Mining XP and perks now when the caster holds a pickaxe, since they look like normal digging. Decide with the user.
- Mana, spell power, cooldowns and cast time are attributes (`AttributeRegistry`), so level bonuses can be plain modifiers.
- The `casting_implement` item component makes right-click cast the spell selected on the wheel; a wand must not have it. Spells in items are `ISpellContainer`.
