# Notes for `discovery/`

Discovering places. `PlaceFinder` finds places nobody has seen yet from the seed (bounties, the innkeeper). `Discovery` checks each player once a second against the `bobquest:discoverable` structure tag and shows a vanilla title card; `DiscoveryData` (`ModAttachments.DISCOVERY`) keeps each player's `Place`s (dimension, structure, start chunk) for the journal and maps.
