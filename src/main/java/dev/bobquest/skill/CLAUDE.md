# Notes for `skill/`

Skills, the XP curve, per-player data (`ModAttachments.SKILLS`) and `SkillEvents`, which holds every XP source and its constants.

## Rules for new skill work

- Each skill: XP sources in `SkillEvents` (only when `earnsXp(player)`, which means survival), perk effects in `perk/<Skill>Perks.java`, then GameTests, then flip `active` in perks.py.
- No XP from player-placed blocks; reduced XP from spawner mobs.
