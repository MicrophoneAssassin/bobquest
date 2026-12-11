# Bobquest

A NeoForge mod for Minecraft 1.21.1 that adds RPG progression to vanilla: skills that level by doing, perk trees, generated towns and dungeons, and exploration features. It's built for a private server of 4 to 8 players.

Design plan: https://claude.ai/artifact/EJcJthC91JSrahH1BfvGC3

## Setup

- Java 21 (Temurin)
- Mod id `bobquest`, package `dev.bobquest`

## Common commands

```powershell
.\gradlew.bat build        # build the mod jar into build/libs
.\gradlew.bat runServer    # start a dev server (run/ folder)
.\gradlew.bat runClient    # start a dev client
.\gradlew.bat runGameTestServer  # run automated in-game tests
```

Built from the official NeoForge MDK (see `TEMPLATE_LICENSE.txt`).
