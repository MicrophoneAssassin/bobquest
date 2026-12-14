# Commands

## In-game commands

Where a command takes `players`, `@a` picks everyone online.

| Command | Who | What it does |
| --- | --- | --- |
| `/bobquest skills [player]` | Anyone (self), operators (others) | Show levels, progress and perk points |
| `/bobquest skill set <players> <skill\|all> <level>` | Operators | Jump a skill (or every skill) to a level |
| `/bobquest skill addxp <players> <skill> <xp>` | Operators | Add raw XP |
| `/bobquest reset <player>` | Operators | Wipe a player's skills |
| `/bobquest places [player]` | Anyone (self), operators (others) | List discovered places |
| `/bobquest places forget <player>` | Operators | Wipe a player's discovered places |
| `/bobquest region` | Anyone | Show the region you're in and how dangerous it is |
| `/bobquest xprate [multiplier]` | Operators | Show or change the XP multiplier live (10 = 10x faster) |
| `/bobquest perks [player]` | Anyone (self), operators (others) | List unlocked perks and unspent points |
| `/bobquest perk tree <skill>` | Anyone | Show a skill's perk tree; click a perk to unlock it |
| `/bobquest perk info <perk>` | Anyone | Show what a perk does and what it needs |
| `/bobquest perk unlock <perk>` | Anyone | Spend a perk point |
| `/bobquest perk reset [player]` | Operators | Refund all of a player's perk points |
| `/bobquest perk points <players> <amount>` | Operators | Give perk points on top of those from levels (negative takes them back) |
| `/bobquest perk grant <players> <perk\|all>` | Operators | Unlock a perk, or every perk, for free, ignoring level and order |
| `/bobquest kit <adventurer\|crafter\|iron\|mage\|wands\|artifacts\|test> [players]` | Operators | Hand out a kit: a starter pack, the same as the tavern chests, or `iron` (iron armor, weapons and tools, shield, bow, 128 arrows, food), `mage` (the starting spellbook and Fire Wand) `wands` (one of each), `artifacts` (all six; carrying one stops fast travel) or `test` (iron gear, the spellbook and named shulker boxes of uniques, magic, town things and coins, meals and crafting supplies). Armor goes on if the slot is free. `/bobquest kit iron @a` equips everyone online |
| `/bobquest coins <players> <amount>` | Operators | Give coins worth that many copper |
| `/bobquest bless <blessing> [players]` | Operators | Give a shrine blessing, replacing the current one |
| `/bobquest spawn all` | Operators | Build one of each of Bobquest's places on fitting ground near you, with links to them. Builds over whatever is there, so use a test world |
| `/bobquest spawn <structure>` | Operators | Build one place, also from other mods. It can be discovered and gets its guards and stash, unlike with `/place structure` |
| `/bobquest spawnshrines` | Operators | Build the three starter tavern shrines in a world made before them |
| `/bobquest towns` | Anyone | List every claimed town |
| `/bobquest townupgrade [town\|all]` | Operators | Raise the town you stand in, a town by name, or every town one level, for free. Anything already delivered towards that level is used up |
| `/bobquest townlevel <level> [town]` | Operators | Set the level of the town you stand in, or of a town by name |
| `/bobquest castle` | Operators | Show where the castle is and how far each wing has come |
| `/bobquest castle place [here]` | Operators | Build the castle near spawn, or with its gate in front of you |
| `/bobquest castle advance [wing]` | Operators | Finish a wing's current stage (by default the first wing that isn't restored) |
| `/bobquest castle stage <wing> <stage>` | Operators | Put a wing at a stage; 0 is the ruin, 3 the restored gatehouse, 2 any other restored wing |
| `/bobquest castle map [players]` | Operators | Hand out another map to the castle |
| `/bobquest castle tp [players]` | Operators | Go to the castle's courtyard, or send players there |
| `/bobquest castle artifact <artifact> [remove]` | Operators | Put an artifact on its pedestal, or take it off again |
| `/bobquest castle artifact <artifact> next` | Operators | Start its search over, with the artifact in the next new place of the right kind |
| `/bobquest castle forget` | Operators | Stop treating the castle as one (its blocks stay and the vault's contents drop), so another can be placed |
| `/bobquest bonus <bonus>` | Operators | Make the plain gear in your hand Superior, with that bonus |
| `/bobquest unique <unique\|all> [players]` | Operators | Hand out a unique item, or all twelve; doesn't count as finding them |
| `/bobquest refill` | Operators | Refill cleared places now instead of waiting. A place still waits until nobody is in or near it |
| `/bobquest party` | Anyone | Show your party, role and invites |
| `/bobquest party invite\|accept\|decline <player>` | Anyone | Invite someone, or answer their invite |
| `/bobquest party leave` | Anyone | Leave your party |
| `/bobquest party kick <player>` | Party leader | Remove a member |
| `/bobquest party role <role>` | Anyone | Pick your role |
| `/bobquest leave` | Anyone | Go back to the entrance of the big dungeon you're in, after opening a main chest |
