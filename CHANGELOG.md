# Changelog

All notable changes to TerraCore. Versions follow [Semantic Versioning](https://semver.org/).

## [1.1.0] - 2026-12-29

TerraCore becomes a modpack in one mod: an inspector, a recipe guide and a map that know about the seasons, together with livestock, cooking, expeditions and harsher dimensions.

**Update the server and every client together.** The network protocol changed, so 1.0.0 and 1.1.0 cannot connect to each other. Back up your worlds first, as with any update.

### Added

**TerraLens, TerraRecipes and Atlas**

- **TerraLens** describes the block or creature you look at, with readings from TerraCore blocks such as growth, soil fertility, boiler pressure and cooking progress.
- **TerraRecipes** lists every item beside inventories, with search, pinned items, recipes, uses and a button that fills the crafting grid. The server sends the recipes, including those from datapacks.
- **Atlas** adds a minimap and a world map in the colors of the current season, cave slices, waypoints that can be shared in the chat, and automatic markers for your last death, tent and cargo sled.
- The Cartographer's Compass, required to see the map only when the immersive option is on.
- TerraLens and TerraRecipes turn themselves off when a similar mod is installed: Jade, WTHIT or The One Probe, and JEI, EMI or REI.

**World and climate**

- Seasonal ambient sounds, all synthesized for the mod, with subtitles and volume controls.
- Visible breath in the cold, fireflies on summer nights, and screen effects for hypothermia and hyperthermia.
- Weathervane, wall calendar, and a wall thermometer that drives a comparator.
- Constant extreme heat in the Nether and cold in the End, each with its own toggle and temperature.
- The cryogenic core, which cools an icebox without ice and reinforces the climatized chestplate.

**Survival**

- Farm animals stop breeding and producing when left in the winter cold. An enclosed barn with a stocked hay trough keeps them well.
- Villagers shelter from extreme weather, farmers have seasonal trades, and villages heated by a radiator give discounts in winter.
- The iron pot cooks stews, soups, broths and jams, and makes iced drinks. Hot dishes and iced drinks help against the cold and the heat.
- The fermentation barrel makes pickles, cider and mead, which keep for about a year.
- A sleeping bag that never changes the respawn point, and a cargo sled pulled by tamed wolves, horses, donkeys or mules.

**Datapacks and other mods**

- [DATAPACKS.md](DATAPACKS.md) documents every tag and data map, with tested examples.
- The `terracore:clothing_insulation` data map gives insulation to any clothing.

### Changed

- The Survivor's Almanac was rebuilt with 13 tabs and shows your own key bindings.
- Wild herbs, raspberries and chanterelles now also sprout in chunks generated before the mod was installed.
- `climate.humidityMultiplier` and `climate.precipitationFrequencyMultiplier`, which had no effect in 1.0.0, now work.
- `server.pauseWhenEmpty`, on by default, stops the seasonal clock, disasters and spoilage while no player is online.
- `hud.chatBehavior` hides or raises a HUD in a bottom corner while the chat is open.

### Key bindings

All of them can be changed in the game's controls.

| Key | Where | What it does |
|---|---|---|
| `R` | Over an item | Shows how to make it |
| `U` | Over an item | Shows what it is used for |
| `A` | Over an item | Pins or unpins it |
| `O` | In an inventory | Turns TerraRecipes on or off |
| `M` | In the world | Opens the world map |
| `B` | In the world | Creates a waypoint where you are |
| `Z` | In the world | Goes through the minimap zoom levels |
| `=` / `-` | In the world | Zooms the minimap in or out |
| `N` | In the world | Shows or hides the minimap |
| `V` | In the world | Shows or hides the waypoints |
| `J` | In the world | Turns TerraLens on or off |

### Languages

- Every text is available in English (`en_us`) and Brazilian Portuguese (`pt_br`), with 1177 translated keys in each. Automated tests keep both complete.

## [1.0.0] - 2026-12-28

First release, for Minecraft 26.4.1 on NeoForge.

### Added

- Four seasons with three phases each, variable day length, snow, ice, mud, puddles, and seasonal foliage and grass colors.
- Air temperature from biome, altitude, season, time and rain, plus wind.
- Body temperature, wet clothes, fur and linen clothing, and the climatized suit.
- Enclosed shelters with insulation, heat sources and smoke, and a portable tent.
- Food spoilage, cellars, salting, smoking, the icebox, the thermal barrel and varied-diet bonuses.
- Seasonal crops, frost, greenhouses, soil fertility, crop rotation and compost.
- Whetstone sharpening, forge heating, and water or oil tempering.
- Monsoons, heat waves, gales and blizzards, with forecasts and equipment.
- Reinforced campfire, brick oven, water wheel, steam boiler, heat pipes and radiators.
- Hunting pressure, animals that seek shelter, wolf packs and wild plants.
- Thirst, safe water, fractures, bleeding and colds.
- The Survivor's Almanac, an advancement tree, a configurable HUD and the `/terracore` commands.
- English and Brazilian Portuguese.

[1.1.0]: https://github.com/giulianolagni/TerraCore/compare/v1.0.0...v1.1.0
[1.0.0]: https://github.com/giulianolagni/TerraCore/releases/tag/v1.0.0
