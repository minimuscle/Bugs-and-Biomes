# Bugs and Biomes

Bugs and Biomes is a Fabric mod for Minecraft Java Edition 1.20.1.

Craft the Entomologist Field Guide from one vanilla book, or find it in the Bugs and Biomes creative tab. The guide shows the Bug Net recipe and records each species the first time a player catches it with the net.

## Develop

Point `JAVA_HOME` at a JDK 21 installation. Gradle uses this JDK to build the project, and the resulting mod targets Java 17.

- Run `./gradlew runClient` to start a development client. Look for `Bugs and Biomes initialized` in the log.
- Run `./gradlew build` to produce `build/libs/bugs-and-biomes-0.1.0.jar`.
- On Windows, use `gradlew.bat` in place of `./gradlew`.

To load the built JAR in Minecraft 1.20.1, use Fabric Loader 0.18.4 or newer. Put the mod JAR, Fabric API 0.92.6 for 1.20.1, and [Patchouli 1.20.1-85 for Fabric](https://modrinth.com/mod/patchouli/version/1.20.1-85-fabric) in the `mods` folder on the client and server.
