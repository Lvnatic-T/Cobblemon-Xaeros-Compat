# CobbleXaeroIcons

Client mod for Minecraft 1.21.1 on Fabric and NeoForge. Original author SharKz, edits by Lvnatic. All Rights Reserved.

## Open and build

Extract into an empty folder. Open the root folder in IntelliJ IDEA, select the Gradle wrapper, and set both Project SDK and Gradle JVM to JDK 21. Allow Gradle to finish importing. The initial import downloads Minecraft and both loaders.

Run `build-both.bat` on Windows or use the following tasks from the project root. On macOS and Linux use `./gradlew` in place of `.\gradlew.bat`.

| Task            | Windows PowerShell                   |
|-----------------|--------------------------------------|
| Build both      | `.\gradlew.bat clean build`          |
| Build Fabric    | `.\gradlew.bat :fabric:build`        |
| Build NeoForge  | `.\gradlew.bat :neoforge:build`      |
| Run Fabric      | `.\gradlew.bat :fabric:runClient`    |
| Run NeoForge    | `.\gradlew.bat :neoforge:runClient`  |

Install only the matching release jar from `fabric/build/libs/` or `neoforge/build/libs/`. Skip jars ending in `-sources.jar` or `-dev.jar`. Install Cobblemon and Xaero's Minimap for the same loader, plus Fabric API on Fabric or Kotlin for Forge on NeoForge. World Map is optional. The development runs include it. Minimap supplies XaeroLib.

## Maintain the project

Both Gradle projects compile the same files from `common/src/main/java` and package `common/src/main/resources`. Keep the command tree, texture selection, variant keys, mapping logic, mixins and WIKI.md there. Each loader directory contains its startup class, metadata and build settings. Dependency versions live in the root gradle.properties. The NeoForge platform flag lives in neoforge/gradle.properties.

The original optional development hook remains available via `-Pdevrun`. The original source archive did not include a DevRun class. Leave this flag off for normal launches.

## Check each client

1. Confirm the log contains `CobbleXaeroIcons ready` and check `config/cobblexaeroicons/WIKI.md`.
2. Load an icon pack and enter a world with nearby Pokémon. Run `/cobblexaeroicons variants` and `/cobblexaeroicons variants 64`. Check the reported keys, sprites and pack names.
3. Compare a base texture and a layered variant on the radar. Change a mapping and reload with F3+T. Check that the command output and icon both update.
4. Repeat with World Map removed to check the Minimap-only installation.
