# Parties and shrines

## Parties

Everyone who logs in joins the same party, and a player who hasn't picked a role yet is asked for one. If you leave or are removed, you stay out until you accept an invite. In a world that already has parties, the biggest one becomes the shared party and other parties stay as they are. Server owners can turn this off with `autoJoinParty` in `config/bobquest-common.toml`.

Press **O** to open the party screen. Invite anyone online, accept or decline invites, and leave; the leader can remove members. Parties have no size limit. You can also use `/bobquest party` in chat.

Each player picks the role they want to play in their party, and anyone can pick any role. A role's buff is on while you're in a party with another member online:

| Role | Buff |
| --- | --- |
| Guardian | +2 hearts, 25% knockback resistance |
| Striker | 10% more damage to mobs, melee and ranged |
| Scout | 10% faster on foot, 3 more blocks of safe falling |
| Medic | Heals you and party members within 16 blocks half a heart every 5 seconds |
| Prospector | Breaks blocks 15% faster |

When a party member gets a kill bonus, party members within 32 blocks get half of it, in the skill of the weapon they're holding (Blades, Axes or Archery), the higher of Sorcery and Mending if they hold a staff, a wand's own skill (Mending for the Healing Wand, Sorcery for the others), or Defense otherwise. The Feast perk shares meal buffs with party members.

Party members' names show in their role's color (white without a role), through walls, while they sneak and from as far away as the server sends players to you. Distant names stay readable. F1 hides them along with the rest of the HUD.

While another member is online, a **party compass** shows at the top of the screen: each member's head, framed in their role's color, sits in the direction they are, at any distance. Members to your sides or behind you wait at the end you should turn towards. An arrow over or under a head means that member is well above or below you. Face someone to see their name and how far away they are. Members in another dimension are named with the dimension they're in. Boss bars move down to make room. To hide the compass, turn off Party Compass in the mod's client settings.

Press **Z** (changeable in Controls) to **ping** the block, mob, item or player you're looking at, up to 256 blocks away. You and party members within 256 blocks hear a bell and see a diamond there for 10 seconds, through walls, with what it is, who pinged it and how far away it is; it also shows on the party compass. Pings are in the pinger's role color, or red for hostile mobs, and follow whatever was pinged. A new ping replaces your last one.

## Hired companions

With [Modern Companions](https://modrinth.com/mod/modern-companions) installed (it's in the modpack), you can hire companions that fight for you. They come from **Summon Gems**: use one, then feed the companion what it asks for. Two gems are in the starter tavern's chest, and more turn up now and then in the chests of taverns, smithies and alchemists. From [danger level](exploring.md#regions-and-danger) 2, stashes and the extra finds in dangerous places can hold gems of better companions.

Companions, tamed animals and summoned creatures never hurt their owner's party, what fights for it, or the iron golems of a claimed town. A companion that dies leaves a Resurrection Scroll, which needs a **Nether Star** to bring it back. Besides the Wither's, stars are a rare find in stashes and chests at danger 3 and up.

The mod's own houses don't generate, and the pack turns off its money.

## Shrines

Right-click a shrine's altar to take its blessing. You carry one blessing at a time: praying at another shrine replaces it. Once the [castle's](castle.md#the-castle) Chapel is restored everyone can carry two, and a third replaces the older. It lasts until you die, or beyond once the [Gravekeeper's Lantern](castle.md#the-castle) stands at the castle (milk and totems don't remove it) and shows as a status effect.

| Blessing | Effect | Where |
| --- | --- | --- |
| Stone | +20% mining speed | Starter tavern |
| Ward | +2 armor | Starter tavern |
| Hearth | Heals half a heart every 5 seconds while your hunger bar is above 3 | Starter tavern |
| Night | Night vision | Wild and town shrines |
| Wind | +10% speed | Wild and town shrines |
| Hunt | +10% damage to mobs | Wild and town shrines |
| Fortune | +50% coins from chests and mobs; each stack in a chest you open has a 20% chance to come doubled | Rarer, 1000+ blocks from the world's centre |
| Learning | +10% skill XP | Rarer, 1000+ blocks from the world's centre |

Three shrines (Stone, Ward, Hearth) stand in front of the starter tavern in new worlds; `/bobquest spawnshrines` builds them in a world made before shrines existed. Wayside shrines are small stone platforms, under a roof on four pillars or ringed by standing stones, found anywhere in the overworld, and about half of all towns have one. Shrines can't be broken in survival.
