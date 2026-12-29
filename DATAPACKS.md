# TerraCore datapack guide

TerraCore reads most of its per-item and per-block rules from **data maps** (a value for each entry) and **tags** (lists of entries). A datapack or another mod can add to them, change them or remove from them, without code.

This guide is for TerraCore on Minecraft 26.4.1 with NeoForge 26.4.1. The unit tests load every JSON example below with the game's own readers.

- [Getting started](#getting-started)
- [Food: shelf life, water and effects](#food-shelf-life-water-and-effects)
- [Nutrition groups](#nutrition-groups)
- [Cooking and fermentation recipes](#cooking-and-fermentation-recipes)
- [Crop seasons](#crop-seasons)
- [Clothing insulation](#clothing-insulation)
- [Heat and cold sources](#heat-and-cold-sources)
- [Other data maps](#other-data-maps)
- [Tag reference](#tag-reference)
- [Farmer trades](#farmer-trades)
- [Checking your pack](#checking-your-pack)

## Getting started

**In a datapack**, create this folder in `<world>/datapacks/`:

```text
my_pack/
├── pack.mcmeta
└── data/
    └── terracore/
        ├── data_maps/
        │   ├── block/
        │   └── item/
        ├── recipe/
        └── tags/
            ├── block/
            ├── entity_type/
            ├── item/
            └── worldgen/biome/
```

`pack.mcmeta`

```json
{
  "pack": {
    "description": "TerraCore support for Example Mod",
    "min_format": 129,
    "max_format": 129
  }
}
```

**In a mod**, put the same `data/terracore/...` files in `src/main/resources`. TerraCore is not needed at compile time. Without it, the tags are harmless and NeoForge only logs a warning about each unknown data map.

Run `/reload` after changing a file. Your files are **added** to TerraCore's: write only the entries you want to add or change. The examples use the made-up namespace `examplemod`; replace it with a real one.

### Tag files

`data/terracore/tags/item/nutrition/grain.json`

```json
{
  "values": [
    "minecraft:bread",
    "#c:foods/bread",
    { "id": "examplemod:rice_ball", "required": false }
  ]
}
```

- `#` includes another tag.
- **Use `"required": false` for entries of a mod that may be missing.** Otherwise one unknown ID makes the game discard the whole tag, including TerraCore's entries.
- `"remove": ["minecraft:bread"]` takes entries out, and `"replace": true` discards what other packs added.

### Data map files

`data/terracore/data_maps/item/shelf_life.json`

```json
{
  "values": {
    "minecraft:bread": 12,
    "#c:foods/pie": 7,
    "examplemod:rice_ball": {
      "neoforge:conditions": [
        { "type": "neoforge:mod_loaded", "modid": "examplemod" }
      ],
      "neoforge:value": 4
    }
  },
  "remove": ["minecraft:cookie"]
}
```

- Keys are IDs or tags, written with `#`. If two packs set the same entry, the pack loaded last wins.
- In one file, do not give different values to an item and to a tag that contains it: the order between them is not guaranteed.
- An entry whose ID does not exist is skipped and logged as an error. The condition above avoids the message.
- When the value is an object, put its fields next to `neoforge:conditions`, without `neoforge:value`.

## Food: shelf life, water and effects

`data/terracore/data_maps/item/shelf_life.json`

```json
{
  "values": {
    "examplemod:rice_ball": 4,
    "examplemod:hardtack": 30
  }
}
```

The value is in Minecraft days, in mild weather and with no care taken. Seasons, climate, cellars, salt and smoke change it from there. **An item without a value never spoils.**

TerraCore already gives values to the common tags `c:foods/raw_meat`, `c:foods/cooked_meat`, `c:foods/cooked_fish`, `c:foods/soup`, `c:foods/berry`, `c:foods/pie`, `c:foods/bread` and `c:foods/cookie`. A food in one of them needs nothing else.

For something that keeps for a whole calendar year, however long the seasons are, use the tag `terracore:preserves` instead. It takes priority over the data map:

`data/terracore/tags/item/preserves.json`

```json
{
  "values": [
    { "id": "examplemod:canned_beans", "required": false }
  ]
}
```

**Hydration**, in points out of 20, gained when the item is eaten or drunk:

`data/terracore/data_maps/item/hydration.json`

```json
{
  "values": {
    "examplemod:lemonade": 6,
    "examplemod:orange": 2
  }
}
```

**Effects** left by a meal or drink:

`data/terracore/data_maps/item/meal_effects.json`

```json
{
  "values": {
    "examplemod:chili": {
      "effect": "terracore:internal_warmth",
      "level": 2,
      "seconds": 300
    },
    "examplemod:lemonade": {
      "effect": "terracore:internal_cooling",
      "seconds": 180
    }
  }
}
```

`terracore:internal_warmth` and `terracore:internal_cooling` protect from cold and heat like 5 °C of clothing per level, and cancel each other. Any other effect also works. `level` starts at 1, its default.

## Nutrition groups

An item belongs to every group whose tag contains it. It must be food, that is, have the `minecraft:food` component.

| Tag | Group | Already includes |
|---|---|---|
| `terracore:nutrition/protein` | Protein | `c:foods/raw_meat`, `c:foods/cooked_meat`, `c:foods/raw_fish`, `c:foods/cooked_fish` |
| `terracore:nutrition/vegetable` | Vegetables | `c:foods/vegetable`, `c:foods/soup` |
| `terracore:nutrition/grain` | Grains | `c:foods/bread`, `c:foods/cookie`, `c:foods/pie` |
| `terracore:nutrition/fruit` | Fruit | `c:foods/fruit`, `c:foods/berry`, `c:foods/candy`, `c:foods/pie` |

`data/terracore/tags/item/nutrition/grain.json`

```json
{
  "values": [
    { "id": "examplemod:rice_ball", "required": false },
    { "id": "examplemod:hardtack", "required": false }
  ]
}
```

## Cooking and fermentation recipes

Recipes go in your own namespace.

`data/examplemod/recipe/pumpkin_stew.json`

```json
{
  "type": "terracore:preparation",
  "method": "hot",
  "ingredients": [
    "minecraft:pumpkin",
    "#terracore:cooking/vegetables",
    "#terracore:cooking/grains"
  ],
  "container": "minecraft:bowl",
  "time": 400,
  "result": {
    "id": "minecraft:mushroom_stew",
    "count": 2
  }
}
```

| Field | Meaning |
|---|---|
| `method` | `hot`: iron pot over a fire. `cold`: iron pot with no fire below. `fermenting`: fermentation barrel |
| `ingredients` | From 1 to 6, one per unit, in any order. The block has 4 ingredient slots, so use at most 4 different ones |
| `container` | What it is served in. One is used for each item in the result |
| `time` | In ticks: 20 per second, 24000 per day |
| `result` | Item and amount |

A new container must also be in `terracore:serving_containers`, or it will not fit in its slot. The recipe appears in TerraRecipes on its own.

## Crop seasons

Put the **block** of the plant in the tag of each season in which it grows. That is enough for TerraCore to manage it.

| Tag | Meaning |
|---|---|
| `terracore:crops/spring`, `terracore:crops/summer`, `terracore:crops/autumn`, `terracore:crops/winter` | Grows normally in that season. A plant may be in several |
| `terracore:crops/frost_hardy` | Survives frost |
| `terracore:crops` | Plants that the module manages. It includes the four seasons, and any block that extends `CropBlock` also counts |

`data/terracore/tags/block/crops/winter.json`

```json
{
  "values": [
    { "id": "examplemod:winter_cabbage", "required": false }
  ]
}
```

`data/terracore/tags/block/crops/frost_hardy.json`

```json
{
  "values": [
    { "id": "examplemod:winter_cabbage", "required": false }
  ]
}
```

A managed plant that is in no season grows all year. Out of season, plants grow at the speed set by `agriculture.outOfSeasonGrowthMultiplier`, except in a greenhouse.

**Soil use**: how many points of fertility, out of 100, each harvest takes. The default is 5.

`data/terracore/data_maps/block/soil_demand.json`

```json
{
  "values": {
    "examplemod:winter_cabbage": 7
  }
}
```

## Clothing insulation

There are two ways, and both appear in the item's tooltip.

**1. A ready-made category**, through a tag. An item in more than one adds them up.

| Tag | Cold | Heat | Meant for |
|---|---|---|---|
| `terracore:clothing/warm` | +3 °C | -1 °C | Leather and thick cloth |
| `terracore:clothing/fur` | +6 °C | -2 °C | Furs |
| `terracore:clothing/linen` | 0 | +3.5 °C | Light clothes for the sun |
| `terracore:clothing/breathable` | 0 | +1.5 °C | Open or light armor |
| `terracore:clothing/metal` | -0.5 °C | -1 °C | Metal armor |

`data/terracore/tags/item/clothing/warm.json`

```json
{
  "values": [
    { "id": "examplemod:wool_sweater", "required": false }
  ]
}
```

**2. An exact value**, through a data map. It replaces what the tags would give.

`data/terracore/data_maps/item/clothing_insulation.json`

```json
{
  "values": {
    "examplemod:arctic_parka": {
      "cold": 8,
      "heat": -3
    },
    "examplemod:sun_hat": {
      "heat": 2.5
    }
  }
}
```

- Values are in degrees Celsius for each piece. Positive protects, negative makes it worse, and a missing field is 0.
- Only pieces worn in the four armor slots count. A full set of furs with a wool lining gives 36 °C against the cold.
- Pieces in `terracore:clothing/linable` accept a lining at the crafting table, which adds to either way. The tag already includes the game's armor tags, such as `minecraft:chest_armor`.

## Heat and cold sources

`data/terracore/data_maps/block/thermal_block.json`

```json
{
  "values": {
    "examplemod:pellet_stove": {
      "heat": 14,
      "smoke": 0.3,
      "radius": 8
    },
    "examplemod:cooling_unit": {
      "heat": -4
    }
  }
}
```

| Field | Meaning |
|---|---|
| `heat` | Degrees Celsius added to the surroundings. Negative cools. A campfire is 12 and blue ice is -0.8 |
| `smoke` | From 0 to 16, 0 by default. A campfire is 1. Without an outlet, it builds up indoors |
| `radius` | Reach in the open air, from 1 to 12 blocks, 5 by default. Indoors, the heat fills the whole room |

- If the block has the `lit` property, it only counts while lit.
- Outdoors, all sources together add up to 25 °C and take away up to 6 °C.

**Insulation of walls and roofs**, from 0 to 1. The default is 0.35, like stone; planks are 0.55 and wool is 0.9.

`data/terracore/data_maps/block/block_insulation.json`

```json
{
  "values": {
    "examplemod:straw_bricks": 0.8,
    "examplemod:steel_plating": 0.1
  }
}
```

**A block used as a roof must also be in the game's tag `minecraft:blocks_motion_no_leaves`.** Minecraft 26.4 uses it, and not the shape of the block, to decide where the sky begins. Without it, rain falls through the block and a room under it counts as open air.

`data/minecraft/tags/block/blocks_motion_no_leaves.json`

```json
{
  "values": [
    { "id": "examplemod:straw_bricks", "required": false },
    { "id": "examplemod:steel_plating", "required": false }
  ]
}
```

Related block tags: `terracore:airtight`, for blocks that seal a room without filling the whole face, such as panes; `terracore:greenhouse_glazing`, for roofs that let sunlight into a greenhouse; and `terracore:heats_pots`, for blocks that heat an iron pot placed on top.

`data/terracore/tags/block/heats_pots.json`

```json
{
  "values": [
    { "id": "examplemod:pellet_stove", "required": false }
  ]
}
```

## Other data maps

| Data map | Key | Value |
|---|---|---|
| `terracore:coolant` | Item | Days that one unit keeps an icebox cold. Ice is 1 |
| `terracore:suit_fuel` | Item | Whole number of charge for the climatized armor. Coal is 8000 and the full charge is 64000 |
| `terracore:trough_feed` | Item | Whole number of portions for the hay trough, which holds 18. Wheat is 1 and a hay bale is 9 |

`data/terracore/data_maps/item/coolant.json`

```json
{
  "values": {
    "examplemod:dry_ice": 3
  }
}
```

`data/terracore/data_maps/item/suit_fuel.json`

```json
{
  "values": {
    "examplemod:coke": 16000
  }
}
```

`data/terracore/data_maps/item/trough_feed.json`

```json
{
  "values": {
    "examplemod:barley": 1
  }
}
```

## Tag reference

The tags already explained above are not repeated here.

### Items (`data/terracore/tags/item/`)

| Tag | Use |
|---|---|
| `terracore:salt` | Salt for the salting barrel and for recipes |
| `terracore:saltable`, `terracore:smokable` | What the salting barrel and the improved smoker accept |
| `terracore:smoking_fuel` | Fuel for the improved smoker. It burns for as long as in a furnace |
| `terracore:serving_containers` | Bowls, bottles and jars that fit in the container slot of the pot and the barrel |
| `terracore:cooking/meat`, `terracore:cooking/vegetables`, `terracore:cooking/grains` | Ingredients of TerraCore's recipes |
| `terracore:drink_ice` | Ice for cold drinks and for chilling a canteen |
| `terracore:medicinal_herbs` | Herbs for teas and bandages |
| `terracore:heating_fuel` | Fuel for the reinforced campfire, the brick oven and the steam boiler. Like every fuel here, it must also burn in a furnace |
| `terracore:forge_fuel` | Fuel for the forge |
| `terracore:hand_protection` | Items that protect from hot metal when held in the other hand |
| `terracore:sharpenable` | What the sharpening wheel hones |
| `terracore:temperable` | Metal pieces that the forge heats and that can be tempered |
| `terracore:cutting_weapons` | Weapons that may cause bleeding |
| `terracore:clothing/climate_suit` | Pieces of the climatized armor. They use the charge of TerraCore's chestplate |
| `terracore:repairs_fur_armor`, `terracore:repairs_linen_armor` | Materials that repair those clothes on an anvil |

### Blocks (`data/terracore/tags/block/`)

| Tag | Use |
|---|---|
| `terracore:food_storage` | Containers in which food keeps better in a cellar |
| `terracore:dry_vegetation` | Plants that may catch fire in a heat wave |
| `terracore:snowy_ground` | Ground on which snow boots and skis are fast |
| `terracore:footprints/snow`, `terracore:footprints/mud` | Ground that shows footprints |

### Entities (`data/terracore/tags/entity_type/`)

| Tag | Use |
|---|---|
| `terracore:livestock` | Farm animals that suffer from the winter cold and eat from hay troughs |
| `terracore:seeks_shelter` | Animals that take cover in storms. Only works for those that use goals, not brains |
| `terracore:sled_pullers` | Animals that can pull a cargo sled once tamed |
| `terracore:winter_prey` | Large prey that wolf packs hunt in harsh winters |
| `terracore:cutting_attackers` | Creatures whose attacks may cause bleeding |
| `terracore:wind_immune` | Entities that strong winds do not push |
| `terracore:no_breath_vapor` | Creatures whose breath is not visible in the cold |

### Biomes (`data/terracore/tags/worldgen/biome/`)

| Tag | Use |
|---|---|
| `terracore:grows/medicinal_herb`, `terracore:grows/wild_raspberry`, `terracore:grows/golden_chanterelle` | Where each wild plant grows |
| `terracore:ambience/insects`, `terracore:ambience/birds`, `terracore:ambience/fireflies` | Where cicadas and crickets are heard, birds sing and fireflies appear |

## Farmer trades

The seasonal trades of farmers are the trade sets `data/terracore/trade_set/farmer/winter.json` and `spring.json`. Each one lists trades from `data/<namespace>/villager_trade/`, in the game's own format. A trade set file **replaces** TerraCore's, so list every trade you want to keep.

`data/terracore/trade_set/farmer/spring.json`

```json
{
  "amount": 3,
  "random_sequence": "terracore:trade_set/farmer/spring",
  "trades": [
    "terracore:farmer/spring/medicinal_herb",
    "terracore:farmer/spring/wild_raspberry",
    "terracore:farmer/spring/cherry_sapling"
  ]
}
```

## Checking your pack

1. Run `/reload` and look for `data map` or `tag` errors in the log.
2. Hover over the item: the tooltip shows shelf life, hydration, nutrition groups, effects, insulation and planting seasons.
3. Look at a planted crop or a machine with TerraLens (`J`) to see its readings.
4. Hang a wall thermometer near a heat source to measure its effect.
