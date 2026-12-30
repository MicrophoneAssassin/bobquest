# Notes for `economy/`

Coins (`Coin`, worth 1/9/81 copper; `Coins` counts, pays with change and hands out), chest coins (`CoinLootModifier`; `isChest` says which loot tables count, other mods' included, and `fillsChest` leaves out pots and dispensers using one), mob coins (`CoinDrops`), and the coin exchange block with its per-player daily emerald cap (`ModAttachments.EXCHANGE`). Tunable numbers are in `Config`. `SneakUse` lets sneaking players use the exchange and the master anvil with an item in hand, which vanilla skips.
