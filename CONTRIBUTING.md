# Working on Bobquest with Cline

How to make your own copy (a fork), build something with an AI agent, and send it back. It's written for Windows, VS Code and Cline with a local Qwen model, but any agent works. The rules for the agent itself are in [AGENTS.md](AGENTS.md).

## 1. Set up (once)

You need [Git](https://git-scm.com/download/win) and Java 21 ([Temurin](https://adoptium.net/temurin/releases/?version=21)). Python is only needed for the scripts in `tools/`.

1. Sign in to GitHub, open [the Bobquest repo](https://github.com/MicrophoneAssassin/bobquest), click **Fork**, then **Create fork**.
2. In a terminal, go to the folder where you keep projects and run these one at a time, with your GitHub name in the first:

```powershell
git clone https://github.com/YOUR-NAME/bobquest.git
cd bobquest
git remote add upstream https://github.com/MicrophoneAssassin/bobquest.git
git remote -v
```

The last one should list `origin` (your fork) and `upstream` (the main repo).

3. Check that it builds. The first time is slow, because it downloads Minecraft:

```powershell
.\gradlew.bat compileJava
```

It should end with `BUILD SUCCESSFUL`.

4. In VS Code, use **File > Open Folder** and pick the `bobquest` folder itself, so Cline sees the whole project.

## 2. Set up Cline (once)

- **Context length:** at least 32k, more if it stays fast. Set it where the model runs (LM Studio or Ollama) and to the same number in Cline. The defaults are often too small, and then the model forgets its instructions.
- **Compact prompt:** if Cline's settings for your model offer it, turn it on. It leaves more room for code.
- **Auto-approve:** allow reading files. Keep approving edits and commands yourself.
- **Memory:** unload the model before you run the tests or the game if your PC runs short of RAM.

## 3. Pick a task

Start with the first kind and work down. Tell the repo's owner what you're taking before you start, so you don't both build the same thing. A [GitHub issue](https://github.com/MicrophoneAssassin/bobquest/issues) is a good place.

1. **Play and fix.** Most of 0.1.2 has never been seen in-game. Run `.\gradlew.bat runClient`, work through a section of the [testing checklist](docs/TESTING.md), and fix one thing that's wrong. This helps the most and teaches you the mod.
2. **Tune.** Change a number that feels off: coins, XP, how often good gear turns up.
3. **Build an Easy idea** from the [ideas page](docs/IDEAS.md), in small pieces. Skill books are a good first one: start with just one book that gives one skill level, and add finding them in chests later.

Leave Medium and Hard ideas until a few pull requests have gone in. Artifacts are being built already, so skip those.

## 4. Build it

Start every task from the newest version, on its own branch:

```powershell
git fetch upstream
git switch -c skill-books upstream/main
```

**Plan.** Start a **new Cline task**, switch to **Plan** mode and paste this:

```text
Read AGENTS.md in full and follow it. It says which parts of CLAUDE.md to read.

Task: <one small thing, and how I can tell it works>

Don't change anything yet. Find the most similar feature in the code and tell me:
1. which files you will change or add, and why
2. the steps, each small enough to compile on its own
3. how it will be tested
```

Read the plan. If it touches more than about five files, ask for a smaller first piece.

**Build.** Switch to **Act** mode:

```text
Do step 1 only. Then run .\gradlew.bat compileJava, fix any errors, and stop.
```

Look at the changes, then ask for the next step. When all are done:

```text
Add a GameTest for this, like the ones in src/main/java/dev/bobquest/test/.
Then run .\gradlew.bat runGameTestServer and show me the result.
```

**Try it** with `.\gradlew.bat runClient`. The tests can't see how things look.

### When the model gets stuck

- It made up a class or method: "That doesn't exist in NeoForge 1.21.1. Find code in this repo that does something similar and copy how it does it."
- It repeats the same mistake: start a new Cline task, and paste only the error and the file's name.
- It made a mess: use Cline's checkpoints to go back to before the bad step.

## 5. Send it back

See what changed, then add the files by name and commit:

```powershell
git status
git diff
git add path/to/file1 path/to/file2
git commit -m "Add skill books"
git push -u origin skill-books
```

Open your fork on GitHub and click **Compare & pull request**. Check that it goes to `MicrophoneAssassin/bobquest`, branch `main`. Write what you changed, whether all tests passed, and what you saw in-game.

To change something after that, commit and push on the same branch; the pull request updates itself. For the next task, start again at step 3. You don't need to fork again.

### If GitHub says there are conflicts

Someone changed the same lines. On your branch:

```powershell
git fetch upstream
git merge upstream/main
```

Then tell Cline: "Resolve the merge conflicts. Keep both sides' features, and ask me if they can't both stay." Run the tests again, commit and push.
