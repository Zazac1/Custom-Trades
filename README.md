![Custom Trades](media/banner.png)

# Custom Trades

**Give a villager a profession, paint their outfit and decide what they trade from novice to master.**

Turn an amethyst block into a lapidary’s workstation, sell a shard for one emerald, then let an apprentice turn the shard and two more emeralds into a spyglass. You can try this example straight from the editor.

[Modrinth project](https://modrinth.com/mod/custom-trades-mod) (private draft) · [Report an issue](https://github.com/Zazac1/Custom-Trades/issues) · [Source code](https://github.com/Zazac1/Custom-Trades)

The beta is available here as source. The Modrinth project is a private draft. Most of the first implementation and the English page text were produced with generative AI assistance. The mod does not use generative AI at runtime.

## ✨ Features

- Create custom professions or edit the 13 working vanilla professions.
- Choose up to four eligible workstation blocks per profession.
- Preview a villager in 3D while editing their clothing.
- Set one or two costs, a result, quantities, uses, villager XP and a price multiplier.
- Browse vanilla offers by profession and level. Replace or disable supported entries.
- Keep separate world configurations and a reusable local library.
- Use the editor and its seven-step guide in English or French.

![The Lapidary and its amethyst workstation](media/editor.png)

## 🛠️ Your first profession

1. **Select a world** in Custom Trades or open the editor while playing. Choose **Create a villager** to start with a sample profession.
2. Keep the lapidary’s amethyst block or pick an unused workstation. Choose an outfit and review all five levels.
3. Select **Review**, then **Add / update**. Save the library. If the editor shows **Restart required**, fully restart the game or dedicated server.
4. Place the workstation near an unemployed adult during working hours. Give the villager a clear path to the block. The editor defines a profession. It does not spawn a villager.

For a vanilla profession, **Add** keeps the original workstation. **Replace** disables the original match once all replacement blocks are registered. Existing claims may remain. A block already reserved as a different point of interest cannot be reassigned here.

![A two-cost spyglass trade at apprentice level](media/offer.png)

## 🎨 Outfits and textures

Start with a blank layer or a vanilla profession layer from your installation. Paint with hex colors, sample a pixel, zoom, undo and import or export a 64 × 64 PNG. Erasing a pixel hides that part of the profession layer. Shift-click restores inheritance. The biome selector changes the preview only.

Exports contain your overlay. Keep the original file if you use transparent edits. Some external image editors discard the extra mask that distinguishes an erased pixel from an inherited one.

![Pixel editor with a live preview of the lapidary](media/paint.png)

## 💎 Trades and custom items

Use **Default villagers** to browse the vanilla trade pool. The game still chooses which entries a villager receives. Changing an offer affects future rolls and newly unlocked levels. **Existing offers are preserved.** Restocking replenishes a villager’s own offers.

Use **Custom items** in a world to capture a held stack. Supported components such as a custom name and an enchantment glint can travel with it. An input may also match a stack with extra components. Test modded items before building a progression system around them.

## 📚 Libraries and worlds

| Target | Where changes apply |
| --- | --- |
| Global Library | Local templates you can import into a world |
| Selected world | The save folder you chose |
| Connected server | The active world, subject to server permissions |

Import and export operate on a book of definitions. A global template must be imported and saved to affect a world. Imports reject conflicting keys.

## 🎮 Singleplayer and server access

Install Custom Trades and Fabric API in the `mods` folder. Use the same Custom Trades build and registry capacities on the dedicated server and all clients.

- **Singleplayer** — Use the emerald button in the pause menu. From the title screen, use the emerald button or the configuration page in Mod Menu when installed.
- **Dedicated server** — Editing requires gamemaster command permission, normally operator level 2 or higher. Other players can trade. Dedicated server support is experimental. Start with a disposable world. Large catalogs can make synchronization noticeably slower.

## 🛡️ Configuration and backups

**Back up the world and the entire `config/customtrades` directory together.** Keep the world folder name. Avoid removing the mod from a world containing custom professions. Test upgrades on a copy.

- The default pool reserves **8 custom professions** and **64 workstation block IDs**. To expand, create `config/customtrades/pool.properties` before launch on each installation.

```properties
professions=32
pois=128
```

- **32 professions and 128 block IDs are the beta ceilings.** Workstation IDs are shared across worlds on one installation. Retiring a saved profession preserves its slot for older villagers. Lowering the settings will not shrink an established pool.
- A new block binding needs a restart. Previously placed blocks may need to be placed again. Avoid common terrain blocks that would create large numbers of points of interest.
- A world book is limited to 800,000 bytes, including overlays. The complete library is limited to 4,000,000 bytes. There are also limits of 64 rows per profession, 32 captured items per book and a separate network budget. Highly detailed data may reach these limits earlier.

## 📦 Supported versions

| Minecraft Java | Loader | Fabric API | Java | Optional |
| --- | --- | --- | --- | --- |
| 26.4 | Fabric Loader 0.20.1 | [0.169.4+26.4](https://modrinth.com/mod/fabric-api/version/7GNp109z) | 25 | [Mod Menu 22.0.0-rc.1](https://modrinth.com/mod/modmenu/version/hlDwy5VJ) |

## Build and screenshots

Use JDK 25 and Gradle 9.8.0. Run `gradlew.bat build` on Windows or `./gradlew build` on macOS and Linux from the repository root. The mod JAR is written to `build/libs/`. The `fabric/26.4` branch contains this Minecraft line.

[View the full gallery](media/README.md) · [Changelog](CHANGELOG.md) · [License and credits](NOTICE.md)

## 💚 Made for players, modpacks and servers

Build a village around a resource, make a shop for a quest or give a familiar profession a new look. This is an early beta. When [reporting a problem](https://github.com/Zazac1/Custom-Trades/issues), include your game and mod versions, the profession, and whether the villager had already traded.

## Custom mod family

Explore [Custom Recipe](https://modrinth.com/mod/custom-recipes-mod), [Custom Music Disc](https://modrinth.com/mod/custom-music-disc-cmd) and the [Custom (Modpack Tools) collection](https://modrinth.com/collection/A8UoEtAf). Each mod works independently. Game and loader support varies by project.
