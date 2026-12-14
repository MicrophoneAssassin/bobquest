# Testing checklist

For version 0.1.6 (`bobquest-0.1.6.jar`). Nothing here has been seen in-game yet unless it's ticked or says so. The automated tests cover the rules; what's needed from you is how things look and feel.

**This list is for at least two people playing together.** **A** is whoever hosts, **B** is everyone else. Where a line names A or B, do it that way round, then swap if you like. Where it doesn't, do it side by side and tick it once it's right for everyone.

When something is off, note what you did, what happened and what you expected. A screenshot helps with anything about looks. If the game crashes, keep the newest file in `.minecraft/crash-reports`.

**Short on time?** These matter most:

1. The whole 0.1.6 modpack starts (sections 9 to 15). Please do this first: nobody has started all of it together.
2. The new landscapes, in two or three new worlds (section 13).
3. Wildlife and hired companions (section 14).
4. From 0.1.6: the innkeeper in a level 2 town, and the handy mods (section 15).
5. From 0.1.5: bounty boards and places that refill.
6. From 0.1.3: regions and danger (end of section 5), also on JourneyMap, pins and notes (section 6) and milestones (sections 5, 6 and 8).

After those, gear, towns, artifacts, wands and staffs from earlier versions are still waiting.

## Before you start

Play on a [server](INSTALL.md#running-a-server), or, on the same home network, A opens a world and picks **Open to LAN** with **Allow Commands: ON**. On a server, type `op <name>` in its console for every tester, so everyone can use the commands below. The handiest ones are on one page: [testing commands](TESTING-COMMANDS.md).

- [ ] Everyone is in the same world at the same time, and everyone can use `/bobquest kit iron`
- [ ] Everyone and the server have the same Bobquest jar and the five magic mods ([install guide](INSTALL.md))
- [ ] Old worlds are backed up
- [ ] With the modpack: import `Bobquest-0.1.6.mrpack` as its own instance
- [ ] Make a **new** world with **Allow Commands** on: new places only show up in new land, and the castle and tavern are built when a world is made
- [X] Play in survival: skills earn no XP in creative

Handy commands, where `@a` means everyone online: `/bobquest kit test @a` (nearly everything at once: iron gear, spellbook, and named shulker boxes of uniques, magic, town things and coins, meals and crafting supplies; start with an empty inventory), `/bobquest kit artifacts` (all six, for one person only, since the castle needs each once; carrying one stops fast travel), `/bobquest kit iron @a` (gear for everyone), `/bobquest skill set @a all 50`, `/bobquest perk grant @a all`, `/bobquest coins @a 500`, `/bobquest castle tp @a`, `/bobquest xprate 10` (put it back with `/bobquest xprate 1`). `/bobquest spawn all` builds one of each of our places near you (camp with its guards, hamlet, homestead, watchtower, shrine) and gives links to them; `/bobquest spawn <structure>` builds one, also from other mods. It builds over whatever stands there, so use a test world. To bring everyone to you, use `/tp @a @s`. To judge how places sit on the land, use generated ones: `/locate structure` gives coordinates you can click to teleport.

## 1. Quick check (10 minutes, everyone)

The ticks are from one player. Everyone checks these on their own screen, B most of all: joining someone else's world is where things go wrong.

- [ ] B joins A's world without an error, and gets a wand and spellbook too
- [ ] The starter chest holds two Summon Gems, one each for two players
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

One pings, the others look; then swap:

- [ ] The text is readable and a good size, both close up and 100+ blocks away
- [ ] A hostile mob shows in red with a lower bell, and the marker follows it
- [ ] The marker goes away when the mob dies, and otherwise after 10 seconds
- [ ] Dropped items show their name and how many
- [X] You can ping through a window
- [X] Pinging the sky says there's nothing to ping
- [X] Holding Z down pings only once

Seeing each other's:

- [X] You see each other's pings in the pinger's role color, with their name and the right distance
- [X] A ping behind you shows as a diamond at the end of the compass, and you can turn to find it
- [X] The bell isn't annoying after a while

## 3. Magic

Tried on 2026-12-13: magic works great. Wands and the changes to staffs, below, are newer.

- [x] Firebolt, Icicle and Heal all work
- [ ] For both of you, damage spells raise Sorcery, and healing raises Mending
- [ ] Both skills level at about the speed of the others
- [ ] Spells raise no Blades, Axes or Archery, even with a sword in hand
- [ ] Try some perks from each tree (`/bobquest perk grant @a all`): do they feel worth a point?

On each other (be in the same party):

- [X] Your attack spells don't hurt or push party members
- [ ] Your healing circles heal them, and raise your Mending
- [ ] A summons a creature: it leaves B alone, also after B hits it by accident

Wands and staffs (`/bobquest kit wands @a`, and `/give @s irons_spellbooks:graybeard_staff`):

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

Take six each, then swap. One uses the item while the other watches: it has to look right from both sides.

- [ ] `/bobquest unique all @a`: look at all twelve in hand and worn, on yourself and on each other, and check the icons and tooltips
- [ ] Longwatch's string draws back properly, and its target glows for everyone. B hits A's marked target: B does 20% more damage too
- [ ] Vesper's burst, Upheaval's throw and Quiet Word's double damage from behind feel good
- [ ] Sexton's Spade digs 3x3, and one block while sneaking
- [ ] Candlejack places your torches in the dark, and stops while you sneak
- [ ] Magpie pulls items in, and stops while you sneak. Is it annoying for the other player?
- [ ] Gossamer: cobwebs and berry bushes don't slow you
- [ ] Long Way Down: jump off something high next to some mobs
- [ ] Lychgate, Ossuary and Near Miss do what their tooltips say
- [ ] Chests sometimes hold Fine or Superior gear. Is it too often, or too rare?

## 5. Guarded places and dungeons

- [ ] `/locate structure bobquest:bandit_camp`: the camp sits well on the ground, and the fight is fair for two. Does it get too easy together?
- [ ] Killing the leader opens the stash, and both journals mark the place cleared, also for whoever didn't land the last hit
- [ ] Each player gets their own loot from the stash, also with both of you looking in it at once. B can come back later for what they left
- [ ] Clear a bandit camp, leave something in your stash, then walk 30 blocks or more away and use `/bobquest refill` (operators; without it, seven in-game days). Coming back, the leader and guards are there again and the stash is sealed. After killing the leader you find what you left plus new loot
- [ ] It doesn't refill while one of you is still inside, and nobody sees the guards pop into view
- [ ] The same in a YUNG's dungeon: opened main chests have new loot, and broken spawners are back
- [ ] The first place anyone clears is announced to everyone as a milestone, with a bell. After a restart, clearing another place doesn't announce it again
- [ ] With Structory: `/locate structure structory:graveyard` has undead guards
- [ ] With YUNG's: `/locate structure betterdungeons:zombie_dungeon`. Opening a main chest gives both of you a link back to the entrance. A uses it, B stays, and B's link still works after that
- [ ] Chests in dungeons, towers and ocean ruins sometimes hold an extra find. Is it good enough?

Regions and danger (new in 0.1.3):

- [ ] Split up into different regions: each of you sees only your own region's message
- [ ] Joining a world and walking into a new region shows its name and danger above the hotbar, and walking along a border doesn't keep repeating it
- [ ] The names suit the land. Are regions (about 800 blocks) too big, or too small?
- [ ] `/bobquest region` agrees with the message, and says danger 4 in the deep dark
- [ ] Danger goes up at a good pace: 2 about 1000 blocks from spawn, 4 about 3000. The Nether starts at 2 and the End at 3
- [ ] A guarded place at danger 3 or 4 is clearly harder than one near spawn, also with two of you, and worth it
- [ ] JourneyMap (M) shows the regions: white borders, shading by danger, and names that are easy to read. The terrain, places and towns are still clear underneath
- [ ] The borders on the map are where the message above the hotbar appears (it waits until you're a few steps past one)
- [ ] The Nether and the End have their own regions on the map, and after a long trip new ones appear ahead of you

## 6. Towns, journal and travel

- [ ] A claims a village with a Town Charter: the name shows for both of you as you walk in and out
- [ ] A gives B a nickname on the charter screen: it shows over B's head, in chat and in the tab list while B is in town
- [ ] B can't rename the town or break its charter (only testable on a server: `deop <name>` B first, and `op` them again after)
- [ ] Both deliver to the same project, with the screen open at the same time: the count is right for both. Or use `/bobquest townupgrade`, up to level 5
- [ ] The first town to reach level 3, and later level 5, is announced as a milestone
- [ ] Mobs don't spawn or break things inside the border
- [x] Set a waystone, name it, and travel between it and the tavern (waystones and the journal work, 2026-12-13)
- [ ] A finds a waystone B has never been to: B can travel there too while you're in the same party, and can't rename it or take it down (the same: only without operator rights)
- [ ] A level 3 town works as a travel point for both of you
- [ ] With Easy NPC: Core, an innkeeper moves into a level 2 town and stands by a bounty board in it, or else by the charter
- [ ] Both talk to the innkeeper at the same time and ask about places: each gets an answer that fits what they have discovered, and the place is really there
- [ ] Putting up another bounty board in the town moves the innkeeper to it; hitting the innkeeper does nothing
- [ ] After a server restart the innkeeper is still there, and there is only one
- [ ] Filled maps show your places, towns, waystones and pins
- [ ] Pins and notes are private: B sees none of A's, also not on maps
- [ ] Journal, Pins tab: pin a few spots with and without a name, change a color, delete one. The seven tabs and the bottom line fit at your GUI scale
- [ ] Journal, Notes tab: write a long note, scroll it, close the journal halfway through typing and find it saved. Typing a "j" doesn't close the journal
- [ ] JourneyMap (M) shows the same ones
- [ ] Bounty board: there's one in front of the starter tavern in a new world, facing the door, and one inside generated taverns. It looks like a notice board, also in your hand
- [ ] Both open the same board: you see the same four or five jobs, and both can take the same one. The screen fits at your GUI scale, also with five jobs offered and three taken
- [ ] Both take a kill job, then only A kills: it counts for B too while you're close together in the party, and both get paid at a board
- [ ] Hand in part of an item job, then the rest. The pay feels right for the work
- [ ] Journal, Jobs tab: your progress shows, and giving up a job asks first
- [ ] A board in a more dangerous region has other jobs that pay more, and kills near spawn don't count for them
- [ ] Many boards also have a "Clear this place" job. Both take it: the distance and direction are right, and a held map and JourneyMap (M) mark the place with a red cross
- [ ] Go there and beat the leader (or open the main chest of a big dungeon) together: the job is done for both, the cross is gone, and the pay feels right for the trip
- [ ] Only A takes such a job and stays away while B clears the place: A is told, and keeps the job until the place refills (`/bobquest refill`) or gives it up
- [ ] Opening a board doesn't make the game stutter, also the first time in a region that day

## 7. The castle

- [ ] In a brand-new world, hold the Old Castle Map right after joining: the game stays smooth, and the map fills in as the land loads
- [ ] The Old Castle Map leads you to it. Once one of you finds it, the Castle tab shows it for both
- [x] `/bobquest castle advance` a stage at a time: look at each wing as it's rebuilt (the wings look great, 2026-12-13)
- [ ] The steward's table is clear about what's needed, and both of you can deliver to the same stage
- [ ] Both open the vault at once: nothing is lost or doubled
- [ ] The master's anvil, the vault and the Chapel's altars work
- [ ] Changing furniture looks right
- [ ] Artifacts: an older world gets six pedestals in front of the Great Hall, and using one shows its riddle
- [ ] `/give @s bobquest:drowned_bell`, then use it on its pedestal (the one with green prismarine set into it): the statue rises and everyone is told
- [ ] `/bobquest castle artifact bandit_kings_crown next`, then kill a bandit camp's leader (`/locate structure bobquest:bandit_camp`): they drop the crown, and it glows on the ground
- [ ] Carry it home: waystones refuse you, but not your partner. Hand it over, and it's the other way round. Drop it, then use its pedestal: it says where it lies
- [ ] The same with `gravekeepers_lantern` and a main chest in a YUNG's dungeon
- [ ] The same with `drowned_bell` (a chest in an ocean ruin, or an elder guardian), `wayfarers_boot` (a chest in a tower 1000+ blocks from spawn), `cinder_heart` (a chest in a nether fortress) and `hollow_star` (a chest in an end city)
- [ ] With the boot's statue up everyone is faster on paths, also while jumping, and stepping on and off them doesn't make the view jump too much
- [ ] With the lantern's statue up, die with a blessing: you still have it. With the crown's, mobs drop more coins
- [ ] `/bobquest castle artifact <name>` for all six: each statue looks like what it is, and they suit the courtyard

## 8. Party and server

- [ ] Pick different roles: each buff works while both are online (`Guardian` gives two hearts, `Medic` heals the other) and stops when the other logs out
- [ ] A kills a mob with B within 32 blocks: B gets XP too, in the skill of what B holds
- [ ] B leaves the party and rejoins by invite, on the party screen (O). B isn't put back in by itself after logging in again
- [ ] One of you dies, or goes to the Nether: the compass and the other's screen keep up
- [ ] A and B each pray at a different shrine: each keeps their own blessing
- [ ] Everyone lands in the same party and is asked to pick a role
- [ ] The compass points at the right people (tried before only with stand-in players)
- [ ] Names show through walls in role colors
- [ ] Milestones turn up for 10 places discovered between all of you, and for 5 places cleared with at least two of you there. Are there too many, or too few?
- [ ] A world that was played before milestones existed doesn't announce what you had already done
- [ ] No lag or disconnects over a longer session

Sections 9 to 14 need their mods on the server and for every player; the [install guide](INSTALL.md#who-needs-what) says which. Where a line says "the game starts", that means for everyone, and B can join.

## 9. Extra: more places

Only with Dungeons and Taverns, Towns and Towers and the two mods it needs (modpacks from 0.1.2 on include them), in a separate new world:

- [ ] The game starts with all of them in
- [ ] Their places show a proper name when you find them, for each of you the first time
- [ ] Their villages can be claimed with a charter
- [ ] Their chests hold coins

## 10. Extra: minecart trains

Only with Modern Minecarts (modpacks from 0.1.3 on include it):

- [ ] The game starts with it in
- [ ] Sneak and right-click minecarts with a chain to link them, and ride in one each
- [ ] A furnace minecart pulls the others, also round corners and with two players riding
- [ ] Copper rails are faster than powered rails

## 11. Extra: more mobs

Only with Friends&Foes, Variants&Ventures, Creeper Overhaul and the two mods they need (modpacks from 0.1.3 on include them), in a separate new world:

- [ ] The game starts with all of them in
- [ ] Creepers, zombies and skeletons look right for their biome, and fights don't feel harder than before
- [ ] The new hostile mobs give combat XP, also to a party member nearby, and drop coins
- [ ] The new creepers don't spawn in a claimed town, and their explosions don't damage it
- [ ] With the Headsman perk, axe kills of the new creepers sometimes drop a creeper head
- [ ] An iceologer's cabin, an illusioner's shack or training grounds, and the Wildfire Citadel in the Nether show their names when you find them

## 12. Extra: horses, carts, ships, furniture and cosmetic armor

Only with AstikorCarts Redux, Horseman, Callable Horses, Small Ships, Another Furniture and Cosmetic Armor Reworked Forked (modpacks from 0.1.3 on include them):

- [ ] The game starts with all of them in
- [ ] After joining a world, K, O, V, R and Z still do only what Bobquest and the magic mods use them for
- [ ] U makes the horse you're on yours, H calls it from far away, and Y shows its stats. With a horse each, you each call only your own
- [ ] Horseman's copper horn also calls a horse. Do we want both ways?
- [ ] N hitches a cart to a horse, and it follows smoothly with a second player riding
- [ ] A ship sails with several players aboard, and X works the sail
- [ ] A magic ring and cosmetic armor can be worn at the same time, and both screens are easy to find. The other player sees the cosmetic armor
- [ ] Furniture fits the look of the tavern and the castle
- [ ] Another player's horse, cart or ship inside a claimed town isn't a problem; a player's cannonballs do break blocks there, like their TNT does

## 13. Extra: new landscapes, food and trinkets

Only with Terralith, Bounded Not Free, Farmer's Delight, Brewin' And Chewin' and Artifacts (modpacks from 0.1.4 on include them), in separate new worlds, two or three of them:

- [ ] The game starts with all of them in
- [ ] `/worldlayout validate` has nothing to report, and `/worldlayout compat` lists Lithostitched
- [ ] B can join, and walking in different directions at once doesn't cause much lag
- [ ] The starter tavern stands well on the new land, and the land around it is good to build on
- [ ] Harsh biomes stay out: none of the dark or frozen ones within about 1000 blocks of the middle, no volcanoes or Yellowstone within 2000. Where one was held back there's taiga instead; does that look natural?
- [ ] JourneyMap's danger colors fit the land: volcanic peaks and Yellowstone are 3, a volcanic crater 4
- [x] Homesteads, hamlets and bandit camps turn up in the new biomes and stand well on the ground (built with `/bobquest spawn all`; steep land, but fine, 2026-12-14)
- [ ] No heavy lag on reaching a new place. Seen once, at a homestead right after `/bobquest spawn all` in a new world; gone after rejoining, cause unknown (the server kept up, so look at the client). If it's back, before quitting: a screenshot with F3 open (FPS, memory, `ms ticks`), and whether a map was in hand
- [ ] Terralith's places show their names; mage towers and the Frozen Spire have a leader and a stash, and aren't too hard with the mobs they bring themselves
- [ ] The starter chest and tavern chests hold new food and drinks
- [ ] Farmer's Delight has a cooking pot too. Is having two confusing?
- [ ] No underground campsites or mimic chests from Artifacts

## 14. Extra: wildlife and hired companions

Only with Naturalist, Critters and Companions and Modern Companions (modpacks from 0.1.4 on include them), in a new world:

- [ ] The game starts with all of them in
- [ ] Wild animals turn up in their own biomes, not too many of them, and there are still enough farm animals (Naturalist takes cows, sheep, pigs and chickens out of savannas, and pigs out of forests)
- [ ] None of Modern Companions' houses in the world, and none of its coins or credit cards in chests
- [ ] The starter chest holds two Summon Gems. Take one each: using it and feeding the companion what it asks for hires it
- [ ] Two players in a party with a companion each: neither companion turns on the other player or their companion, also after an arrow or a spell hits the wrong one
- [ ] In a town of level 3 or higher, companions leave the iron golems alone, also when you hit one
- [ ] A companion fights with a Fine or Superior weapon and wears improved armor; a mage casts from an Iron's Spells spellbook
- [ ] Companions don't make fights too easy, and finding better ones in dangerous places feels worth it
- [ ] A fallen companion leaves a Resurrection Scroll, which needs a Nether Star. Stars are also a rare find at danger 3 and up; is that often enough for two?

## 15. Extra: handy mods

Only with Jade, Comforts, Corpse, Enchantment Descriptions, Inventory Profiles Next and Sophisticated Backpacks (plus their dependencies):

- [ ] The game starts with all of them in, and B can join
- [ ] **Keys:** K, O, J, Z, R, V, U and X still work as before; `;` opens Corpse's Death History, `B` opens a worn backpack, `C` uses its deposit or restock upgrade on a chest, and `'` adds a JourneyMap waypoint
- [ ] **Jade:** looking at blocks, chests and mobs shows the Jade tooltip; numpad keys (`KP_0`–`KP_5`) and `Shift` work without clashing
- [ ] **Comforts:** sleep in a sleeping bag away from home and die or use a waystone: your bed respawn doesn't move; hang and use a hammock during the day
- [ ] **Corpse:** die inside a claimed town and outside one: a corpse spawns holding your inventory (note Curios/Cosmetic Armor items follow their own mod rules), skills/perks/attachments stay intact with no extra penalty, and non-player explosions in town don't destroy it
- [ ] **Enchantment Descriptions:** hover over an enchanted item or book to read its description
- [ ] **Inventory Profiles Next:** sorting (`R` in a chest or the inventory) works, and holding `R` in the game only picks spells. No purple arrows on the slots, and its buttons in a chest don't overlap our Sort button (which is hidden when this mod is installed)
- [ ] **Sophisticated Backpacks:** wear and place a backpack; in a claimed town, creepers don't blow up placed backpacks. No monsters wear backpacks, none turn up in chests, the mob catcher upgrades can't be crafted, and an artifact can't be put in a backpack
