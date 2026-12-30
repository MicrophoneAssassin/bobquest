# Bobquest: notes for working on the code

Minecraft 1.21.1, NeoForge 21.1.268 (ModDevGradle), Java 21. Mod id `bobquest`, package `dev.bobquest`. Work goes straight onto `main` and is pushed to github.com/MicrophoneAssassin/bobquest.

## Commands

```powershell
.\gradlew.bat compileJava          # quick check (Mac/Linux: sh gradlew)
.\gradlew.bat runGameTestServer    # all GameTests; look for "All N required tests passed"
.\gradlew.bat build                # jar in build/libs
```

The `tools/*.py` scripts generate code, data, textures, docs and the modpack. Never edit their output by hand; which script makes what is in `tools/CLAUDE.md`.

Minecraft sources for looking up vanilla code: `build/moddev/artifacts/neoforge-21.1.268-sources.jar`.

## Layout

Folders are under `src/main/java/dev/bobquest/`, apart from `tools/`. Before changing a folder, read its `CLAUDE.md`, and put new details there, not here.

With a `CLAUDE.md`:

- `skill/`, `perk/`: skills, XP and perk trees. New skill or perk work: read `skill/CLAUDE.md` for its rules.
- `alchemy/`, `cooking/`: ingredient alchemy; the cooking pot and meal buffs.
- `party/`: parties, pings, role buffs, companions.
- `magic/`: how the Iron's Spells mod fits in; wands and staffs.
- `blessing/`: shrine blessings.
- `economy/`: coins and the exchange block.
- `gear/`: found gear, extra loot and unique items.
- `artifact/`, `castle/`: the six artifacts; the restorable castle.
- `town/`, `townspeople/`: claimed towns and the people in them.
- `journal/`: journal, maps, waystones, fast travel.
- `discovery/`, `region/`: finding places; named regions and danger levels.
- `encounter/`, `dungeon/`, `refill/`: guarded places, YUNG's dungeons, and their refilling.
- `bounty/`: bounty board jobs.
- `history/`: the events our systems post, clears and milestones.
- `structure/`, `structure/gen/`: structure processors and the starter tavern; generated buildings and towns.
- `client/`: client-only code and screens.
- `test/`: GameTests. Read it before writing one.
- `tools/`: the generator scripts.

Without one:

- `registry/`: blocks, items, block entities, recipe types, potions, attachments, data maps.
- `network/`: payloads. `command/`: chat commands. `inventory/`: chest sorting.
- `mixin/` + `src/main/resources/bobquest.mixins.json`: only for places NeoForge has no event (anvil, enchanting table, smithing table, cobwebs, held maps, fire in towns, the title background; `mixin/magic/` changes Iron's Spells). `AnvilScreenMixin` is client-only and can't be covered by GameTests.
- Access transformer: `src/main/resources/META-INF/accesstransformer.cfg`.

## Rules

- Mechanics may be Skyrim-inspired, but no Skyrim names, lore or art.
- Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- Docs: see "Keeping usage low" below.

## Keeping usage low

Agreed with the user (2026-12-14). These apply to every chat.

- **Read little at a time.** Search first (`grep -n`), then read only the lines needed. Keep each command's output under 8,000 characters (`.claude/settings.json` caps Bash output there, so ask for the lines you need); don't print whole files over 200 lines or several files at once. From Gradle, read only errors and result lines.
- **Docs per feature:** only the folder's `CLAUDE.md`, `docs/TESTING.md` and the tick in `docs/ROADMAP.md`. The README's status and the player guide (`docs/guide/`, one page per topic) wait for the release: update them then, from the commit messages since the last tag, opening only the pages that changed.
- **Testing notes:** at most 3 new checks per piece in `docs/TESTING.md`, only for what GameTests can't cover. Section 1 stays at about 10 checks, for what would spoil a play session. Delete a check once the user confirms it, rather than ticking it.
- **Few tests:** cover saving, rewards, XP and multiplayer rules, usually 1 to 4 tests per piece. Skip cosmetic details, texts and tuning numbers. Never drop a test to get a pass.
- **Two test runs per piece:** one when the code and tests are written, one after fixing every failure the first run showed. Go past two only while tests still fail, and fix all the failures before each run.
- **One piece per chat, ending at its commit.** The commit includes the piece's own docs (see above). Anything after it (a release, other docs, planning, the next idea) goes in a new chat: give the user a prompt for it. If a piece passes about 150,000 tokens before its commit, finish it without adding to it.
- **Model:** Sonnet by default: releases, docs, tuning, commands, adding mods, and features that copy an existing pattern (shopkeepers copy the innkeeper). Opus only for new systems and hard bugs. Say which one fits when suggesting the next chat.
