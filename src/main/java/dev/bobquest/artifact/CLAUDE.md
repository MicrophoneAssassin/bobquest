# Notes for `artifact/`

Six artifacts the whole server looks for and brings to the castle, where each raises a statue and helps everyone (the user's design, 2026-12-13). Pedestal spots, statues and who brought what are in `castle/` (`CastleStatues`, `Castle`, `CastleService.offerArtifact`).

- `Artifact`: the six. `ArtifactItem` is the item and `PedestalBlock` the pedestal.
- `ArtifactHunt` (overworld saved data): the search. `search(level, artifact, place)` counts each `Place` once, 20% more likely after each miss, sure at the fifth, and does nothing without a castle. The caller hands the item over: `DungeonWarp.onOpen` (lantern) and `ArtifactPlaces` (chests). `searchBody` also drops it where a mob fell: `EncounterService.dropArtifact` (the encounter JSON's `artifact`) and elder guardians. `lose` makes the next new place certain. `inscription` is what an empty pedestal says.
- `ArtifactPlaces`: the bell, boot, heart and star, in ordinary loot chests of the structures in the tag `bobquest:artifact/<id>` (written by hand, not by `tools/structures.py`). The first unopened loot chest in a place is its search. Monuments have no chests, so an elder guardian counts there. The boot needs the overworld and `FAR` blocks from spawn. Height is ignored, since ocean ruins sink to the sea floor after their bounds are made.
- `ArtifactCarrying`: the trip home. `refuseTravel` is asked by `Travel.travel` and before Iron's far spells; any new way to cross the map must ask it too. It only sees the inventory itself, so `ArtifactItem` refuses to go in containers; Sophisticated Backpacks only respects that with `containerItemsDisallowed` on (`modpack/config/sophisticatedbackpacks-server.toml`), and any new storage mod needs the same check. Items on the ground are invulnerable, glow and last forever.
- `ArtifactPerks`: the bonuses, read by `CoinDrops` (Crown) and `Blessings` (Lantern); the other four are transient attribute modifiers refreshed every 5 ticks. The boot's paths are the block tag `bobquest:paths`.

An artifact that was lost but turns up after all still works: the first one home gets the pedestal, and spare copies do nothing. Copies from `/give` aren't followed.

Dying clears a player's effects before the new player is made, so `Blessings` notes them in the persisted player tag at death and gives them back at respawn.

A new artifact needs: an `Artifact` entry; a way to find it (a tag and `ArtifactPlaces.IN_CHESTS`, `artifact` in an encounter's JSON, or a call to `search`); a bonus in `ArtifactPerks`; a spot and statue in `CastleStatues`; a texture and pedestal inlay in `tools/artifacts.py`; its name, `.desc`, riddle and `bobquest.artifact.bonus.*` texts; and the table in `docs/guide/castle.md`. Tests are in `ArtifactTests`, `CastleTests` and `DungeonTests`.
