# Java Reforged

Java Reforged is a mod for Minecraft Java Edition that adds local split-screen multiplayer, controller support, and various features inspired by the console editions of Minecraft.

<p align="center">
  <img src="docs/screenshots/exploration-2026-12-15.png" alt="Four-player split-screen exploration" width="100%" />
</p>

<p align="center">
  <img src="docs/screenshots/camp-2026-12-15.png" alt="Four players at a campsite" width="32%" />
  <img src="docs/screenshots/ship.png" alt="Four players aboard a ship" width="32%" />
  <img src="docs/screenshots/survival.png" alt="Two-player split-screen survival" width="32%" />
</p>

<p align="center">
  <img alt="Minecraft 26.2" src="https://img.shields.io/badge/Minecraft-26.2-43853d" />
  <a href="https://maven.neoforged.net/releases/net/neoforged/neoforge/26.2.0.67/"><img alt="NeoForge 26.2.0.67" src="https://img.shields.io/badge/NeoForge-26.2.0.67-orange" /></a>
  <img alt="Alpha" src="https://img.shields.io/badge/Status-Alpha-purple" />
</p>

<p align="center">
  <a href="https://github.com/Usernah/MC-Java-Reforged/releases">Downloads</a> ·
  <a href="https://github.com/Usernah/MC-Java-Reforged/issues">Report issues</a>
</p>

## About the project

The project started as an attempt to bring some of the features of Minecraft Legacy Console Edition to Java Edition, mainly local multiplayer and controller support.

While much of the mod is inspired by Legacy, it also incorporates elements from Bedrock Edition, Java Edition, and original designs.

## Features

- **Split-screen:** Up to four local players in a single Minecraft instance, with horizontal and vertical layouts for two players.
- **Controller support:** Independent controls, interface navigation, and contextual control hints.
- **ReforgeUI:** Redesigned menus, containers, screens, and HUD.
- **Customization:** Per-player interface, control, and gameplay settings.
- **Alternative modes:** Different crafting, flight, and building behaviors.
- **Skin system:** Skin selection and registration of custom skins.
- **Interface editor (Beta):** Edit interfaces using the ReforgeUI DSL.

## Installation

1. Install [NeoForge 26.2.0.67](https://maven.neoforged.net/releases/net/neoforged/neoforge/26.2.0.67/) for Minecraft 26.2.
2. Download Java Reforged from the [Releases](https://github.com/Usernah/MC-Java-Reforged/releases) section.
3. Place the `.jar` file in the `mods` folder.
4. Launch Minecraft.

## Compatibility

Due to the changes required to implement local multiplayer in a single instance, Java Reforged may be incompatible with other mods, particularly those that modify rendering, interfaces, or the client itself.

Compatibility with other mods is still being evaluated.

## Development status

Java Reforged is currently in Alpha. Some features are still in development and may change in future versions. Features shown here may not yet be available in the latest public release.

You can report bugs in the [Issues](https://github.com/Usernah/MC-Java-Reforged/issues) section of GitHub or share suggestions on the Discord server.

## License

All rights reserved.

All original source code and assets created for Java Reforged are protected under this license.

Public access to the source code does not grant permission to reuse, modify, redistribute, or publish derivative works without prior authorization.

Third-party components and assets remain subject to their respective licenses and copyright holders.

## Third-party Dependencies

Java Reforged uses the following third-party libraries:

- [SDL3](https://github.com/libsdl-org/SDL)
- [LibSDL4J (isXander's fork)](https://github.com/isXander/libsdl4j-controlify)
- [JNA](https://github.com/java-native-access/jna)
- [JavaCV](https://github.com/bytedeco/javacv)
- [JavaCPP](https://github.com/bytedeco/javacpp)
- [FFmpeg](https://ffmpeg.org/)

All third-party libraries are subject to their respective licenses.
