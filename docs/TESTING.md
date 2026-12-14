# Testing checklist

For version 0.1.4 (`bobquest-0.1.4.jar`). Nothing here has been seen in-game yet unless it's ticked or says so. The automated tests cover the rules; what's needed from you is how things look and feel.

When something is off, note what you did, what happened and what you expected. A screenshot helps with anything about looks. If the game crashes, keep the newest file in `.minecraft/crash-reports`.

**Short on time?** These matter most:

1. The whole 0.1.4 modpack starts (sections 9 to 14). Please do this first: it has more mods than the 0.1.3 one.
2. The new landscapes, in two or three new worlds (section 13).
3. Wildlife and hired companions (section 14).
4. From 0.1.3: regions and danger (end of section 5), also on JourneyMap, pins and notes (section 6) and milestones (sections 5, 6 and 8).

After those, gear, towns, artifacts, wands and staffs from earlier versions are still waiting.

## Before you start

- [ ] Everyone and the server have the same Bobquest jar and the five magic mods ([install guide](INSTALL.md))
- [ ] Old worlds are backed up
- [ ] With the modpack: import `Bobquest-0.1.4.mrpack` as its own instance
- [ ] Make a **new** world with **Allow Commands** on: new places only show up in new land, and the castle and tavern are built when a world is made
- [X] Play in survival: skills earn no XP in creative

Handy commands: `/bobquest kit test` (nearly everything at once: iron gear, spellbook, and named shulker boxes of uniques, magic, town things and coins, meals and crafting supplies; start with an empty inventory), `/bobquest kit artifacts` (all six; carrying one stops fast travel), `/bobquest kit iron @a` (gear for everyone), `/bobquest skill set <player> all 50`, `/bobquest xprate 10` (put it back with `/bobquest xprate 1`). `/bobquest spawn all` builds one of each of our places near you (camp with its guards, hamlet, homestead, watchtower, shrine) and gives links to them; `/bobquest spawn <structure>` builds one, also from other mods. It builds over whatever stands there, so use a test world. To judge how places sit on the land, use generated ones: `/locate structure` gives coordinates you can click to teleport.

## 1. Quick check (10 minutes, one player)

- [X] The game starts and the world loads
- [X] You start in the tavern with a Fire Wand in your pack and a spellbook already worn
- [X] The chat message about magic names the right keys
- [X] K, O and J each open their screen, and the text is easy to read
- [X] The skills screen fits all 14 skills, also at a large GUI Scale
- [X] Hold R to pick Firebolt, then cast it with V, and by right-clicking with the wand
- [X] Press Z while looking at a block: a bell, and a diamond with the block's name
- [X] Log out and back in: no second wand or spellbook
- [ ] The name and danger of the region you're in show above the hotbar for about 5 seconds once the loading screen is gone (fixed in 0.1.4; in 0.1.3 it ran out behind the loading screen)
- [N/A] A world from 0.1.2 opens, with its skills, towns, waystones and castle as they were

## 2. Pings (Z)

Tried on 2026-12-13: pings work great. The details below are left for anyone who wants to check them.

Alone:

- [ ] The text is readable and a good size, both close up and 100+ blocks away
- [ ] A hostile mob shows in red with a lower bell, and the marker follows it
- [ ] The marker goes away when the mob dies, and otherwise after 10 seconds
- [ ] Dropped items show their name and how many
- [X] You can ping through a window
- [X] Pinging the sky says there's nothing to ping
- [X] Holding Z down pings only once

With someone else:

- [X] You see each other's pings in the pinger's role color, with their name and the right distance
- [X] A ping behind you shows as a diamond at the end of the compass, and you can turn to find it
- [X] The bell isn't annoying after a while

## 3. Magic

Tried on 2026-12-13: magic works great. Wands and the changes to staffs, below, are newer.

- [x] Firebolt, Icicle and Heal all work
- [ ] Damage spells raise Sorcery, and healing raises Mending
- [ ] Both skills level at about the speed of the others
- [ ] Spells raise no Blades, Axes or Archery, even with a sword in hand
- [ ] Try some perks from each tree (`/bobquest perk grant <player> all`): do they feel worth a point?

With someone else:

- [X] Your attack spells don't hurt or push party members
- [ ] Your healing circles heal them

Wands and staffs (`/bobquest kit wands`, and `/give @s irons_spellbooks:graybeard_staff`):

- [X] Wands look good in the hand and in the inventory, and the tooltips are clear
- [X] Each wand casts the spells of its element on right-click, and says so when another kind is picked
- [X] Spells you hold or charge work from a wand too (Fire Breath, Fireball)
- [ ] Wands and staffs wear by one per spell, with right-click and with V
- [ ] Book, then wand, then staff: does each step feel worth it? Are staffs too strong?
- [ ] Crafting a wand, and a staff from it, works. Is the staff too cheap or too dear?
- [ ] An anvil mends a wand with Arcane Essence and a staff with an Arcane Ingot
- [ ] Wands turn up in stashes and dungeon chests. Too often, or too rarely?
- [ ] Superior ones with a bonus: hold one and use `/bobquest bonus thrift` or `quickening`

## 4. Gear and uniques

- [ ] `/bobquest unique all`: look at all twelve in hand and worn, and check the icons and tooltips
- [ ] Longwatch's string draws back properly, and its target glows
- [ ] Vesper's burst, Upheaval's throw and Quiet Word's double damage from behind feel good
- [ ] Sexton's Spade digs 3x3, and one block while sneaking
- [ ] Candlejack places your torches in the dark, and stops while you sneak
- [ ] Magpie pulls items in, and stops while you sneak
- [ ] Gossamer: cobwebs and berry bushes don't slow you
- [ ] Long Way Down: jump off something high next to some mobs
- [ ] Lychgate, Ossuary and Near Miss do what their tooltips say
- [ ] Chests sometimes hold Fine or Superior gear. Is it too often, or too rare?

## 5. Guarded places and dungeons

- [ ] `/locate structure bobquest:bandit_camp`: the camp sits well on the ground, and the fight is fair
- [ ] Killing the leader opens the stash, and the journal marks the place cleared
- [ ] Each player gets their own loot from the stash
- [ ] The first place anyone clears is announced to everyone as a milestone, with a bell. After a restart, clearing another place doesn't announce it again
- [ ] With Structory: `/locate structure structory:graveyard` has undead guards
- [ ] With YUNG's: `/locate structure betterdungeons:zombie_dungeon`. Opening a main chest gives a link back to the entrance, and the link works
- [ ] Chests in dungeons, towers and ocean ruins sometimes hold an extra find. Is it good enough?

Regions and danger (new in 0.1.3):

- [ ] Joining a world and walking into a new region shows its name and danger above the hotbar, and walking along a border doesn't keep repeating it
- [ ] The names suit the land. Are regions (about 800 blocks) too big, or too small?
- [ ] `/bobquest region` agrees with the message, and says danger 4 in the deep dark
- [ ] Danger goes up at a good pace: 2 about 1000 blocks from spawn, 4 about 3000. The Nether starts at 2 and the End at 3
- [ ] A guarded place at danger 3 or 4 is clearly harder than one near spawn, and worth it
- [ ] JourneyMap (M) shows the regions: white borders, shading by danger, and names that are easy to read. The terrain, places and towns are still clear underneath
- [ ] The borders on the map are where the message above the hotbar appears (it waits until you're a few steps past one)
- [ ] The Nether and the End have their own regions on the map, and after a long trip new ones appear ahead of you

## 6. Towns, journal and travel

- [ ] Claim a village with a Town Charter: the name shows as you walk in and out
- [ ] Deliver a project, or use `/bobquest townupgrade`, up to level 5
- [ ] The first town to reach level 3, and later level 5, is announced as a milestone
- [ ] Mobs don't spawn or break things inside the border
- [x] Set a waystone, name it, and travel between it and the tavern (waystones and the journal work, 2026-12-13)
- [ ] A level 3 town works as a travel point
- [ ] Filled maps show your places, towns, waystones and pins
- [ ] Journal, Pins tab: pin a few spots with and without a name, change a color, delete one. The six tabs and the bottom line fit at your GUI scale
- [ ] Journal, Notes tab: write a long note, scroll it, close the journal halfway through typing and find it saved. Typing a "j" doesn't close the journal
- [ ] JourneyMap (M) shows the same ones

## 7. The castle

- [ ] The Old Castle Map leads you to it
- [x] `/bobquest castle advance` a stage at a time: look at each wing as it's rebuilt (the wings look great, 2026-12-13)
- [ ] The steward's table is clear about what's needed
- [ ] The master's anvil, the vault and the Chapel's altars work
- [ ] Changing furniture looks right
- [ ] Artifacts: an older world gets six pedestals in front of the Great Hall, and using one shows its riddle
- [ ] `/give @s bobquest:drowned_bell`, then use it on its pedestal (the one with green prismarine set into it): the statue rises and everyone is told
- [ ] `/bobquest castle artifact bandit_kings_crown next`, then kill a bandit camp's leader (`/locate structure bobquest:bandit_camp`): they drop the crown, and it glows on the ground
- [ ] Carry it home: waystones refuse you. Drop it, then use its pedestal: it says where it lies
- [ ] The same with `gravekeepers_lantern` and a main chest in a YUNG's dungeon
- [ ] The same with `drowned_bell` (a chest in an ocean ruin, or an elder guardian), `wayfarers_boot` (a chest in a tower 1000+ blocks from spawn), `cinder_heart` (a chest in a nether fortress) and `hollow_star` (a chest in an end city)
- [ ] With the boot's statue up you're faster on paths, also while jumping, and stepping on and off them doesn't make the view jump too much
- [ ] With the lantern's statue up, die with a blessing: you still have it. With the crown's, mobs drop more coins
- [ ] `/bobquest castle artifact <name>` for all six: each statue looks like what it is, and they suit the courtyard

## 8. Together on the server

- [ ] Everyone lands in the same party and is asked to pick a role
- [ ] The compass points at the right people (tried before only with stand-in players)
- [ ] Names show through walls in role colors
- [ ] Milestones turn up for 10 places discovered between all of you, and for 5 places cleared with at least two of you there. Are there too many, or too few?
- [ ] A world that was played before milestones existed doesn't announce what you had already done
- [ ] No lag or disconnects over a longer session

## 9. Extra: more places

Only with Dungeons and Taverns, Towns and Towers and the two mods it needs (modpacks from 0.1.2 on include them), in a separate new world:

- [ ] The game starts with all of them in
- [ ] Their places show a proper name when you find them
- [ ] Their villages can be claimed with a charter
- [ ] Their chests hold coins

## 10. Extra: minecart trains

Only with Modern Minecarts (modpacks from 0.1.3 on include it):

- [ ] The game starts with it in
- [ ] Sneak and right-click minecarts with a chain to link them
- [ ] A furnace minecart pulls the others, also round corners and with two players riding
- [ ] Copper rails are faster than powered rails

## 11. Extra: more mobs

Only with Friends&Foes, Variants&Ventures, Creeper Overhaul and the two mods they need (modpacks from 0.1.3 on include them), in a separate new world:

- [ ] The game starts with all of them in
- [ ] Creepers, zombies and skeletons look right for their biome, and fights don't feel harder than before
- [ ] The new hostile mobs give combat XP and drop coins
- [ ] The new creepers don't spawn in a claimed town, and their explosions don't damage it
- [ ] With the Headsman perk, axe kills of the new creepers sometimes drop a creeper head
- [ ] An iceologer's cabin, an illusioner's shack or training grounds, and the Wildfire Citadel in the Nether show their names when you find them

## 12. Extra: horses, carts, ships, furniture and cosmetic armor

Only with AstikorCarts Redux, Horseman, Callable Horses, Small Ships, Another Furniture and Cosmetic Armor Reworked Forked (modpacks from 0.1.3 on include them):

- [ ] The game starts with all of them in
- [ ] After joining a world, K, O, V, R and Z still do only what Bobquest and the magic mods use them for
- [ ] U makes the horse you're on yours, H calls it from far away, and Y shows its stats
- [ ] Horseman's copper horn also calls a horse. Do we want both ways?
- [ ] N hitches a cart to a horse, and it follows smoothly with a second player riding
- [ ] A ship sails with several players aboard, and X works the sail
- [ ] A magic ring and cosmetic armor can be worn at the same time, and both screens are easy to find
- [ ] Furniture fits the look of the tavern and the castle
- [ ] Another player's horse, cart or ship inside a claimed town isn't a problem; a player's cannonballs do break blocks there, like their TNT does

## 13. Extra: new landscapes, food and trinkets

Only with Terralith, Bounded Not Free, Farmer's Delight, Brewin' And Chewin' and Artifacts (modpacks from 0.1.4 on include them), in separate new worlds, two or three of them:

- [ ] The game starts with all of them in
- [ ] `/worldlayout validate` has nothing to report, and `/worldlayout compat` lists Lithostitched
- [ ] The starter tavern stands well on the new land, and the land around it is good to build on
- [ ] Harsh biomes stay out: none of the dark or frozen ones within about 1000 blocks of the middle, no volcanoes or Yellowstone within 2000. Where one was held back there's taiga instead; does that look natural?
- [ ] JourneyMap's danger colors fit the land: volcanic peaks and Yellowstone are 3, a volcanic crater 4
- [ ] Homesteads, hamlets and bandit camps turn up in the new biomes and stand well on the ground
- [ ] Terralith's places show their names; mage towers and the Frozen Spire have a leader and a stash, and aren't too hard with the mobs they bring themselves
- [ ] The starter chest and tavern chests hold new food and drinks
- [ ] Farmer's Delight has a cooking pot too. Is having two confusing?
- [ ] No underground campsites or mimic chests from Artifacts

## 14. Extra: wildlife and hired companions

Only with Naturalist, Critters and Companions and Modern Companions (modpacks from 0.1.4 on include them), in a new world:

- [ ] The game starts with all of them in
- [ ] Wild animals turn up in their own biomes, not too many of them, and there are still enough farm animals (Naturalist takes cows, sheep, pigs and chickens out of savannas, and pigs out of forests)
- [ ] None of Modern Companions' houses in the world, and none of its coins or credit cards in chests
- [ ] The starter chest holds one Summon Gem. Using it and feeding the companion what it asks for hires it
- [ ] Two players in a party with a companion each: neither companion turns on the other player or their companion, also after an arrow or a spell hits the wrong one
- [ ] In a town of level 3 or higher, companions leave the iron golems alone, also when you hit one
- [ ] A companion fights with a Fine or Superior weapon and wears improved armor; a mage casts from an Iron's Spells spellbook
- [ ] Companions don't make fights too easy, and finding better ones in dangerous places feels worth it
- [ ] A fallen companion leaves a Resurrection Scroll, which needs a Nether Star. Stars are also a rare find at danger 3 and up; is that often enough?
