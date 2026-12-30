# Instructions for AI coding agents

Bobquest is a Minecraft 1.21.1 RPG mod: NeoForge 21.1.268, Java 21, mod id `bobquest`, package `dev.bobquest`. You are helping a contributor who works from a **fork** and sends pull requests to `MicrophoneAssassin/bobquest`.

## Before you change code

1. Read this whole file.
2. Read the root `CLAUDE.md`. Its "Layout" lists the folders.
3. Read the `CLAUDE.md` in the folder you will change (under `src/main/java/dev/bobquest/`), if it has one. For skill or perk work also read `skill/CLAUDE.md` there, and before writing a test `test/CLAUDE.md`.
4. Read the existing code you will touch, and one similar feature, and copy how they do it.

The `CLAUDE.md` files describe the project for every agent, but two of their rules are only for the owner's agent. **Ignore** "work goes straight onto `main`" and the `Co-Authored-By: Claude` commit line.

## Git rules

- `origin` is the contributor's fork. `upstream` is `MicrophoneAssassin/bobquest`.
- Never commit to `main`, and never push to `upstream`. Don't force-push or rewrite history.
- One branch and one pull request per task. Start each from the latest upstream:

```
git fetch upstream
git switch -c short-task-name upstream/main
```

- Before committing, read `git diff`. Every changed line must belong to the task.
- Add files by name, not with `git add .`. Never commit `run/`, `build/`, or any password or token.
- Push with `git push -u origin short-task-name`. Ask the contributor before pushing or opening a pull request.
- The pull request goes to `main` on `MicrophoneAssassin/bobquest`. Say what changed, what was tested, and what was not.

## Commands

On Windows use `.\gradlew.bat`; on Mac or Linux use `sh gradlew`.

| Command | Use |
| --- | --- |
| `.\gradlew.bat compileJava` | Quick check; run it after every small change |
| `.\gradlew.bat runGameTestServer` | All tests; must end with "All N required tests passed" |
| `.\gradlew.bat runClient` | Starts the game, so the contributor can look at the change |

The first run downloads Minecraft and can take several minutes.

## How to work

- Keep tasks small. If one needs many files, write a short plan and ask the contributor first.
- Change only what the task needs. Don't reformat, rename or tidy other code.
- **Don't guess APIs.** This is NeoForge 1.21.1, not Forge or Fabric, and code from other Minecraft versions often won't compile. If you aren't sure a class or method exists, search this repo, then the Minecraft sources in `build/moddev/artifacts/neoforge-21.1.268-sources.jar` (there after the first build).
- If the same error survives two fixes, stop and show the contributor the full error.
- Never delete or weaken a test to make it pass.
- Never say something works unless you ran it. Screens and visuals can't be covered by the tests, so say when they still need a look in-game.
- Add a GameTest in `src/main/java/dev/bobquest/test/` for new server-side behaviour.
- Update the matching page in `docs/guide/` when players would notice the change.

## Generated files: edit the script, not the output

| To change | Edit, then run |
| --- | --- |
| `PerkList.java`, perk text, `docs/PERKS.md` | `python tools/perks.py` |
| Generated worldgen JSON, place names, `docs/STRUCTURES.md` | `python tools/structures.py` |
| Unique items' textures and models | `python tools/uniques.py` |
| Wands' textures and models | `python tools/wands.py` |
| Artifacts' textures, models and pedestals | `python tools/artifacts.py` |
| The modpack's world layout | `python tools/world_layout.py` |

These rewrite many files, so check with the owner before starting on them: two people doing it at once causes merge conflicts.

## Project rules

- Mechanics may be Skyrim-inspired, but no Skyrim names, lore or art.
- Client-only code stays in `client/`, or a dedicated server will crash.
- Use a mixin only where NeoForge has no event for the job.
- Screens must work without a mouse and fit in 240 GUI units of height.
- Ideas are in `docs/IDEAS.md`. They aren't approved plans, so agree on one with the owner before building it.
