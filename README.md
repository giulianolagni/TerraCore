# TerraCore

A realism and seasons mod for **Minecraft Java Edition 26.4.1** on **NeoForge**.

The year has four seasons that change the climate, day length, crops and wildlife. Players manage body temperature, thirst and injuries, preserve food, build shelters that hold heat, and prepare for monsoons, heat waves, gales and blizzards. Seasonal sounds, visible breath, fireflies and working instruments, such as a weathervane and a wall thermometer, show the weather around them.

It also includes **TerraLens**, which describes the block or creature you look at, **TerraRecipes**, an item list and recipe guide beside every inventory, and the **Atlas**, a seasonal minimap and world map with waypoints.

Current version: **1.1.0** ([changelog](CHANGELOG.md)). Fully available in English and Brazilian Portuguese.

## Download

- **Latest Stable Release (recommended):** [download from GitHub Releases](https://github.com/giulianolagni/TerraCore/releases/latest). Every version stays available in the [release history](https://github.com/giulianolagni/TerraCore/releases).
- **Latest Dev Build (auto-built from `main`):** [download TerraCore-latest.jar](https://github.com/giulianolagni/TerraCore/releases/download/latest/TerraCore-latest.jar). It may be unstable.

1. Install **NeoForge** for **Minecraft 26.4.1** (with **Java 25**).
2. Put the downloaded `.jar` in the `mods` folder.
3. Start the game.

## Requirements

| Item | Version |
|---|---|
| Minecraft Java Edition | 26.4.1 |
| NeoForge | 26.4.1.7-beta or later, for 26.4.1 |
| Java | 25 |

TerraCore depends on no other mod. Install the same version on the **server and every client**.

## Installation

**Client:** install NeoForge for 26.4.1 from [neoforged.net](https://neoforged.net/), copy the TerraCore jar to the game's `mods` folder, and start the NeoForge profile.

**Dedicated server:**

1. Install the server with Java 25: `java -jar neoforge-26.4.1.7-beta-installer.jar --installServer`.
2. Copy the TerraCore jar to the server's `mods` folder.
3. Read the [Minecraft EULA](https://aka.ms/MinecraftEULA) and, if you agree, set `eula=true` in `eula.txt`.
4. Start it with `run.bat` or `run.sh`.
5. Minecraft 26.4.1 enables the whitelist by default: add players with `whitelist add <name>`, or set `white-list=false` in `server.properties`.

In existing worlds, wild plants also sprout in old chunks: herbs in spring, raspberries in summer and chanterelles in autumn. They appear slowly and as sparsely as in new chunks.

## Modules

Each module can be turned off in the config. Its blocks and items stay registered; only the behavior stops.

| Module | What it does |
|---|---|
| `season` | Four seasons with three phases each, variable day length, snow, ice, mud, puddles, and foliage and grass colors |
| `climate` | Air temperature in °C from biome, altitude, season, time and rain; constant extreme heat in the Nether and cold in the End; humidity, precipitation and wind |
| `shelter` | Enclosed rooms, insulation, heat sources and smoke; portable tent |
| `thermal` | Body temperature, wet clothes, fur and linen clothing, climate suit |
| `food` | Spoilage, cellars, salting, smoking, icebox, thermal barrel and varied-diet bonuses; iron pot cooking, iced drinks, and preserves that keep for a year |
| `agriculture` | Seasonal crops, frost, greenhouses, fertility, crop rotation and compost |
| `forge` | Whetstone sharpening, forge heating, and water or oil tempering |
| `disaster` | Monsoon, heat wave, gale and blizzard, with forecasts and equipment |
| `engineering` | Reinforced campfire, brick oven, water wheel, steam boiler, heat pipes and radiators |
| `ecology` | Hunting pressure, animals that seek shelter, wolf packs and wild plants |
| `health` | Thirst, safe water, fractures, bleeding and colds |
| `livestock` | Farm animals that stop producing in the winter cold, and the hay trough that keeps them fed in a barn |
| `village` | Villagers that shelter from extreme weather, seasonal farmer trades and discounts in villages heated by a radiator |
| `expedition` | Sleeping bag that never changes the respawn point, and a cargo sled pulled by tamed wolves or horses |
| `atlas` | Minimap, world map, waypoints, and the Cartographer's Compass for immersive play |

## Getting started

Every player receives the **Survivor's Almanac** on first join. It explains each system, and the advancement tree covers the same topics. A good first year:

1. **Spring:** make a canteen, boil water, plant what is in season and gather medicinal herbs.
2. **Summer:** wear linen, avoid strong sun, pick raspberries and preserve food in a cellar or salting barrel.
3. **Autumn:** stock food and fuel, line clothes with wool and insulate your house. Indoor fires need a chimney.
4. **Winter:** wear furs and grow food in a greenhouse. With iron and copper, heat your base with a boiler, pipes and radiators.
5. **Beyond the Overworld:** take linen and iced drinks to the Nether, and furs lined with wool to the End. Climatized armor works in both. A cryogenic core, made from ice cave materials and the ice balls Frostbites drop, reinforces its cooling or keeps an icebox cold without ice.

## TerraLens and TerraRecipes

**TerraLens** shows a small panel for whatever you look at: name, mod, right tool and whether yours harvests it, breaking progress, redstone, health, armor and owner. TerraCore blocks add their own readings, such as growth, soil fertility, boiler pressure, cooking progress, ice left and the forecast.

**TerraRecipes** lists every item beside inventories, with a search box and pinned items. It covers crafting, furnaces, the stonecutter and smithing, plus salting, smoking, the iron pot, fermentation, sharpening, tempering, the icebox and a farming calendar.

| Key | Where | What it does |
|---|---|---|
| `J` | In the world | Turns TerraLens on or off |
| `O` | In an inventory | Turns TerraRecipes on or off |
| `R` or left-click | Over an item | Shows how to make it |
| `U` or right-click | Over an item | Shows what it is used for |
| `A` | Over an item | Pins or unpins it |
| `Backspace` | In the recipe screen | Goes back to the previous item |

- `R`, `U` and `A` also work over items in the inventory. All keys can be changed in the game's controls.
- Search by name in the game's language, with or without accents. `@mod` filters by mod and `#tag` by tag.
- The `+` button fills the open crafting grid with your items. Hold Shift to fill it with as many as fit.
- Each tool turns itself off if a similar mod is installed: Jade, WTHIT or The One Probe for TerraLens; JEI, EMI or REI for TerraRecipes. The config can keep both.

## Atlas

The minimap and the world map draw the terrain you have seen with its real colors and relief. Vegetation follows the season, snow and ice appear as they are, and underground the map changes to a slice of the caves around you. The map is saved on your computer, separately for each world, server and dimension.

| Key | What it does |
|---|---|
| `M` | Opens the world map |
| `B` | Creates a waypoint where you are |
| `N` | Shows or hides the minimap |
| `V` | Shows or hides the waypoints in the world |
| `=` / `-` | Zooms the minimap in or out |
| `Z` | Goes through the zoom levels |

- On the world map, drag to move, scroll to zoom and right-click to create a waypoint, or to edit the one under the cursor.
- Your last death, your pitched tent and your parked cargo sled are marked on their own. Each can be turned off.
- The share button in the waypoint list sends the place to the chat, where other players can save it with one click.
- Operators and players in creative mode can click a place and teleport to it.
- The frame of the minimap shows the season, the weather and where the wind blows to.

## Commands

All commands require game master permission (operator level 2).

| Command | What it does |
|---|---|
| `/terracore season get` | Shows the season, date and day length |
| `/terracore season set <spring\|summer\|autumn\|winter> <early\|mid\|late>` | Sets the season and phase |
| `/terracore day set <day>` | Sets the day of the year |
| `/terracore forecast` | Shows the next planned disasters |
| `/terracore disaster list` | Lists disasters with season, duration and status |
| `/terracore disaster trigger <monsoon\|heat_wave\|gale\|blizzard>` | Starts a disaster in any season |
| `/terracore disaster stop` | Ends the current disaster |
| `/terracore wildlife` | Shows the hunting pressure in the region |

## Configuration

Files are created in `config` on first run. Every option is described in the file and in the in-game screen (Mods → TerraCore → Config).

| File | Contents |
|---|---|
| `terracore-synced.toml` | Game rules. A server's values are sent to its clients |
| `terracore-client.toml` | Each player's HUD, TerraLens, TerraRecipes, map, waypoints and visual effects |

Common options:

| Option | Default | Effect |
|---|---|---|
| `<module>.enabled` | `true` | Turns a module on or off |
| `server.pauseWhenEmpty` | `true` | Stops the seasonal clock, disasters and spoilage while no player is online |
| `season.daysPerSeason` | `24` | Minecraft days per season |
| `season.startingSeason` | `SPRING` | Season in which a new world starts |
| `season.giveAlmanacOnFirstJoin` | `true` | Gives the almanac on first join |
| `climate.humidityMultiplier` | `1.0` | Air humidity: humid heat feels hotter, food spoils sooner and mud and puddles dry slowly; dry air increases thirst |
| `climate.precipitationFrequencyMultiplier` | `1.0` | How often it rains or snows and for how long, including monsoons and blizzards |
| `climate.netherClimateEnabled`, `climate.netherTemperature` | `true`, `50.0` | Constant extreme heat in the Nether, in °C |
| `climate.endClimateEnabled`, `climate.endTemperature` | `true`, `-25.0` | Constant extreme cold in the End, in °C |
| `food.spoilageRateMultiplier` | `1.0` | Spoilage speed; 0 disables it |
| `health.thirstRateMultiplier` | `1.0` | Thirst speed; 0 disables it |
| `agriculture.outOfSeasonGrowthMultiplier` | `0.25` | Out-of-season growth; 0 prevents it |
| `disaster.frequencyMultiplier` | `1.0` | Disaster frequency; 0 leaves only those started by command |
| `disaster.blockDamageEnabled` | `true` | Lets disasters cause fires and extra snow |
| `ecology.wildRegrowthMultiplier` | `1.0` | How many chunks sprout wild plants on their own; 0 disables it |
| `server.recipeGuideCheatMode` | `false` | Lets creative players and operators take items from the recipe guide's list |
| `lens.enabled`, `recipes.enabled` | `true` | Turns TerraLens or TerraRecipes on or off |
| `lens.positionX`, `lens.positionY`, `lens.scale` | `0.5`, `0.01`, `1.0` | Where the TerraLens panel appears, as a share of the screen, and its size |
| `lens.disableWithJade`, `recipes.disableWithJei` | `true` | Gives way to a similar mod |
| `atlas.requireCompass`, `map.requireCompass` | `false` | Hides the map from anyone not carrying a Cartographer's Compass, for the whole server or only for you |
| `atlas.teleportEnabled`, `atlas.waypointSharingEnabled` | `true` | Allows teleporting from the map and sharing waypoints in the chat |
| `atlas.entityRadius` | `64.0` | How far the minimap may show creatures and players; 0 hides them |
| `map.enabled`, `minimap.enabled`, `waypoints.enabled` | `true` | Turns the map, the minimap or the waypoints on or off |
| `minimap.shape`, `minimap.rotate`, `minimap.anchor` | `ROUND`, `false`, `TOP_RIGHT` | Shape of the minimap, whether it turns with you, and its screen corner |
| `hud.anchor` | `TOP_LEFT` | Screen corner for the HUD |
| `hud.chatBehavior` | `HIDE` | What a HUD in a bottom corner does while the chat is open: `HIDE`, `RAISE` or `KEEP` |

## Datapacks and other mods

Datapacks and other mods can set shelf life, nutrition groups, crop seasons, clothing insulation, heat and cold sources, recipes and more, without code. [DATAPACKS.md](DATAPACKS.md) has the full reference, with examples to copy.

## Building

You need a JDK 25. The Gradle wrapper is included.

```sh
./gradlew build                # compile, run unit tests, create the jar in build/libs/
./gradlew runGameTestServer    # run the in-game tests
./gradlew runClient            # start the game with the mod
```

On Windows PowerShell, use `.\gradlew.bat` instead of `./gradlew`. [CLAUDE.md](CLAUDE.md) covers development commands and constraints.

## License

All rights reserved.
