# Notes for `client/`

Client-only code. Screens extend `BobquestScreen` and must work without a mouse (arrow keys, and controller mods like Controlify, which move vanilla focus): anything clickable is a widget, `SpotButton` for things the screen draws itself, and screens have to fit 240 GUI units of height.

Each screen calls `backing()` from `renderBackground` to put a dark window behind everything it writes. `PartyScreen` (`SkillKeys.OPEN_PARTY`, O) reads `PartyStatePayload.latest`; `JournalScreen` (`SkillKeys.OPEN_JOURNAL`, J) reads `JournalStatePayload.latest`. `SkillKeys` also opens `PartyScreen` as a prompt once per login for party members without a role. `PartyCompassOverlay` is the party compass, a GUI layer at the top of the screen that moves boss bars down.

`OtherModKeys` moves clashing keys of the modpack's horse, cart and ship mods, once per key (`ClientConfig.MOVED_KEYS`); check a new mod's default keys against ours and Iron's Spells' (R, V) and add them there.

`PingMarkers` draws pings in the world (the compass draws them too, from `PingMarkers.spots`), using `PartyNameplates`' text helpers. `PartyNameplates` draws party members' names after the level, replacing the vanilla ones; end the batch between text passes there, since see-through text is sorted within a batch.

`SkillsScreen` (opened with `SkillKeys.OPEN_SKILLS`, K) and `PerkTreeScreen` read the synced `SkillData`; unlocking sends `network/UnlockPerkPayload`, which calls `SkillService.unlockPerk` (shared with the perk command). Screens can't be covered by GameTests.

`ClientSortButton` is the Sort button on chest, barrel and shulker box screens (hidden when Inventory Profiles Next is installed); the sorting itself is `inventory/ContainerSort`.
