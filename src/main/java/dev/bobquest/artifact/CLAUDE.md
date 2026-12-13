# Notes for `artifact/`

Six artifacts the whole server looks for and brings to the castle, where each raises a statue and helps everyone (the user's design, 2026-12-13). Pedestal spots, statues and who brought what are in `castle/` (`CastleStatues`, `Castle`, `CastleService.offerArtifact`).

- `Artifact`: the six. `hidden()` is true once one can be found and has a bonus; until then its pedestal only says the inscription is worn.
- `ArtifactHunt` (overworld saved data): the search. `search(level, artifact, place)` counts each `Place` once, 20% more likely after each miss, sure at the fifth, and does nothing without a castle. The caller hands the item over: `EncounterService.dropArtifact` (the encounter JSON's `artifact`) and `DungeonWarp.onOpen`. `lose` makes the next new place certain. `inscription` is what an empty pedestal says.
- `ArtifactCarrying`: the trip home. `refuseTravel` is asked by `Travel.travel` and before Iron's far spells; any new way to cross the map must ask it too. Items on the ground are invulnerable, glow and last forever.
- `ArtifactPerks`: the bonuses, read by `CoinDrops` (Crown) and `Blessings` (Lantern).

An artifact that was lost but turns up after all still works: the first one home gets the pedestal, and spare copies do nothing. Copies from `/give` aren't followed.

Dying clears a player's effects before the new player is made, so `Blessings` notes them in the persisted player tag at death and gives them back at respawn.

To make another one findable: a call to `search` (or `artifact` in an encounter's JSON), a bonus in `ArtifactPerks`, `hidden` set to true, the `bobquest.artifact.bonus.*` text, and the README table. A wholly new one also needs an `Artifact` entry, a spot and statue in `CastleStatues`, a texture and pedestal inlay in `tools/artifacts.py`, and its name, `.desc` and riddle. Tests are in `ArtifactTests`, `CastleTests` and `DungeonTests`.
