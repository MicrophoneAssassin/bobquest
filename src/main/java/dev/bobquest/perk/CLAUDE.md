# Notes for `perk/`

One `<Skill>Perks` class per tree. `PerkSupport` has shared helpers: `later()` runs a job at the end of the tick, `roll()` (tests force the result with `forcedRolls`), `dropAt`, `smelted`, `keepModifier`.

`tools/perks.py` is the single source of truth for perks. Set a perk's `active` flag to `True` there once its effect is built, then rerun it. The rules for new skill work are in `skill/CLAUDE.md`.
