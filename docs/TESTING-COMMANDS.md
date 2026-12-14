# Testing commands

The commands you need for the [testing checklist](TESTING.md), ready to copy. The full list is in [Commands](guide/commands.md).

You need to be an operator: type `op <name>` in the server console, or open the world to LAN with **Allow Commands: ON**. `@a` means everyone online; use `@s` for only yourself. Press Tab in chat to see the names a command accepts. **Use a test world**: some of these build over what's there.

## Get set up

Enter these one at a time:

```
/bobquest kit test @a
/bobquest skill set @a all 50
/bobquest perk grant @a all
/bobquest coins @a 500
```

`kit test` is iron gear, the spellbook, and named shulker boxes with everything else. Other kits: `iron`, `mage`, `wands`, `artifacts`, `adventurer`, `crafter`.

## Skills

| Command | What it does |
| --- | --- |
| `/bobquest xprate 10` | 10x faster XP for everyone; set it back with `/bobquest xprate 1` |
| `/bobquest perk points @a 10` | Give perk points to spend |
| `/bobquest perk reset` | Refund your perk points |
| `/bobquest reset @s` | Wipe your skills |

## Gear and blessings

| Command | What it does |
| --- | --- |
| `/bobquest unique all @a` | All twelve unique items |
| `/bobquest bonus thrift` | Put a bonus on the plain gear in your hand |
| `/bobquest bless hunt @a` | Give a shrine blessing: `stone`, `night`, `fortune`, `ward`, `wind`, `hunt`, `learning` or `hearth` |

## Places

| Command | What it does |
| --- | --- |
| `/bobquest spawn all` | Build one of each Bobquest place near you, with links to them |
| `/bobquest spawn bobquest:bandit_camp` | Build one place, with its guards and stash |
| `/locate structure bobquest:bandit_camp` | Find a naturally generated one |
| `/bobquest region` | Show the region you're in and its danger |
| `/bobquest refill` | Refill cleared places now, once nobody is near them |
| `/bobquest places forget @s` | Forget your discovered places, to discover them again |

## Towns

Stand in a claimed town for the last two.

| Command | What it does |
| --- | --- |
| `/bobquest towns` | List claimed towns |
| `/bobquest townupgrade` | Raise the town one level for free |
| `/bobquest townlevel 2` | Set the town's level |

## Castle

| Command | What it does |
| --- | --- |
| `/bobquest castle` | Show where it is and how far each wing has come |
| `/bobquest castle tp @a` | Send everyone to the courtyard |
| `/bobquest castle advance` | Finish the current stage of the next wing |
| `/bobquest castle stage hall 0` | Put a wing at a stage (0 is the ruin): `gatehouse`, `hall`, `chapel`, `library`, `forge` or `treasury` |
| `/bobquest castle artifact drowned_bell` | Put an artifact on its pedestal; add `remove` to take it off |

## Automated tests

For working on the code, from the project folder in PowerShell:

```powershell
.\gradlew.bat compileJava          # quick check that it compiles
.\gradlew.bat runGameTestServer    # all GameTests; look for "All N required tests passed"
.\gradlew.bat build                # the jar, in build/libs
```
