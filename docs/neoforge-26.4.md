# NeoForge 26.4 notes

Differences from 1.21.1 that this project ran into, checked against the 26.4.1 sources. The list is not complete, and the local sources win over any documentation.

## Finding the real sources

The game is no longer obfuscated, so names are the official ones. NeoForge itself is not inside the `minecraft-patched` jars.

| Contents | Path |
|---|---|
| Minecraft with NeoForge patches | `build/moddev/artifacts/minecraft-patched-<neo_version>.jar` and `-sources.jar` |
| NeoForge | `<gradle home>/caches/modules-2/files-2.1/net.neoforged/neoforge/<neo_version>/*/` (`-universal.jar`, `-sources.jar`) |
| FML: `ModConfig`, `ModContainer`, `@Mod` (classes only) | `<gradle home>/caches/modules-2/files-2.1/net.neoforged.fancymodloader/loader/13.0.5/*/` |
| testframework (classes only) | `<gradle home>/caches/modules-2/files-2.1/net.neoforged/testframework/<neo_version>/*/` |

`<gradle home>` is usually `~/.gradle`. `gradlew clean` deletes `build/moddev`; `gradlew createMinecraftArtifacts` recreates it.

Extract the sources once into `.gradle/mc-src`, which Git ignores and `clean` keeps:

```sh
mkdir -p .gradle/mc-src
for jar in build/moddev/artifacts/minecraft-patched-*-sources.jar \
  ~/.gradle/caches/modules-2/files-2.1/net.neoforged/neoforge/26.4.1.7-beta/*/*-sources.jar; do
  unzip -qo "$jar" -d .gradle/mc-src
done
```

Then search with `grep -rn RegisterHudLayersEvent .gradle/mc-src/net/neoforged`. For classes without sources, use `javap -cp <jar> 'net.neoforged.fml.config.ModConfig$Type'` from JDK 25. Vanilla recipes, loot and biomes are in `.gradle/mc-src/data/minecraft`; use them as JSON format examples.

## General names

- `ResourceLocation` → `net.minecraft.resources.Identifier`.
- `ChunkPos` is a record: use `x()` and `z()`.
- Vanilla `EntityType`s are in `EntityTypes`. Ready-made keys are in `BlockIds`, `ItemIds` and `EntityTypeIds`.
- `Level#random` is protected: use `level.getRandom()`.
- `Mth.clamp` is gone: use `Math.clamp`.
- Colored and copper blocks and items are collections: `Items.WOOL.white()`, `Blocks.COPPER_BLOCK.weathering().unaffected()`.
- Tags shared by blocks and items (`CHESTS`, `BARRELS`, `GLASS_PANES`) are in `Tags.BlockItems.X`, with `.block()` and `.item()`.

## Config

- `ModConfig.Type` has `LOCAL`, `CLIENT`, `SYNCED` and `STARTUP`. `SERVER` became `SYNCED` and `COMMON` became `LOCAL`.
- The files are `terracore-synced.toml` and `terracore-client.toml`. Screen keys use `terracore.configuration.section.terracore.synced.toml`.
- `SYNCED` values exist only once the server starts; reading them earlier throws `IllegalStateException`. They do not allow `gameRestart()`.

## GUI and HUD

- `GuiGraphics` → `GuiGraphicsExtractor`. `render*`/`draw*` became `extract*`: `Screen#extractRenderState(GuiGraphicsExtractor)`, without mouse or partial tick parameters. Use `graphics.mouseX()`, `mouseY()` and `partialTicks()`.
- `drawString` → `text`, `drawCenteredString` → `centeredText`, `renderOutline` → `outline`, `hLine` → `horizontalLine`, `renderItem` → `item`.
- `blit` and `blitSprite` take a `GuiPipeline` (such as `GuiPipeline.TEXTURED`) from `net.minecraft.client.gui`. `pose()` is a 2D `Matrix3x2fStack`.
- HUD: `RegisterHudLayersEvent`, `HudLayer#render(GuiGraphicsExtractor)` and `VanillaHudLayers`. The old `RegisterGuiLayersEvent`, `LayeredDraw.Layer` and `VanillaGuiLayers` do not exist.
- `Minecraft#screen` → `minecraft.gui.screen()`. The vanilla HUD is `minecraft.gui.hud`; add your bar's height to `rightHeight` or `leftHeight`.
- Open a screen with `minecraft.gui.setScreen(screen)`. `LocalPlayer#openItemGui` only handles the writable book: an item with its own screen needs a client hook such as `AlmanacItem.setScreenOpener`.
- Custom button: `AbstractButton#extractContents` and `onPress(InputWithModifiers)`. Scrolling text: `AbstractTextAreaWidget`, with `getInnerHeight()` and `extractContents`, already clipped and offset.
- Part of a sprite: `blitSprite(pipeline, id, spriteWidth, spriteHeight, texX, texY, x, y, width, height, color)`. Opacity is a trailing `float` in the simple overload, or `ARGB.white(alpha)`.

- Full-screen overlay below the HUD: register the layer above `VanillaHudLayers.CAMERA_OVERLAYS` and draw it with `graphics.blit(pipeline, texture, 0, 0, 0, 0, width, height, width, height, ARGB.white(alpha))`.
- Widgets on another mod's or the game's screen: `ScreenEvent.Init.Post#addListener`, and `ScreenEvent.Render.Foreground` to draw. In a container, cancel both `MouseButtonPressed.Pre` and `MouseButtonReleased.Pre`, or the release outside the inventory drops the held item.
- `minecraft.gui.pushScreenLayer(screen)` opens a screen over a container without closing its menu; `popScreenLayer()` returns to it. `ScreenEvent.Closing` does not fire for either.
- `KeyMapping` takes a `KeyMapping.Category`, a record with an `Identifier` whose name is `key.category.<namespace>.<path>`. Register it with `RegisterKeyMappingsEvent#registerCategory`.
- In the config screen, an `IntValue` whose range spans less than 256 is a slider; a `DoubleValue` is a text box.
- The Mods screen reads the mod description from the key `neoforge.screen.mods.info.description.<modid>`, and falls back to `neoforge.mods.toml`.
- `AbstractWidget#visible` is protected, and `isHighlighted()` replaces `isHoveredOrFocused()`.
- Mouse buttons start at 1: left is 1, middle 2 and right 3. Use `event.isLeftMouse()` and the like instead of numbers.
- Text that may not fit: `graphics.textRenderer().acceptScrolling(text, centerX, left, right, top, bottom)` scrolls it like a button label.
- Custom geometry: implement `GuiElementRenderState` and pass it to `graphics.submitGuiElementRenderState(...)`, with `GuiPipeline.TEXTURED` or `DEFAULT`, `TextureSetup.singleTexture(view, sampler)` or `noTexture()`, and `peekScissorStack()`. Vertices go top-left, bottom-left, bottom-right, top-right. See `MapQuads`.

## Dynamic textures and the camera

- `DynamicTexture` and `AbstractTexture` do not exist. The `com.mojang.renderpearl.api` packages replace them: `RenderSystem.getDevice().createTexture(label, GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, width, height, 1, 1)`, then `createTextureView`. Close both. See `MapTextures`.
- Upload with `NativeImage#writeToGpuTexture(commandEncoder, texture)`; an overload takes a destination, to update only part of it.
- Samplers come from `RenderSystem.getSamplerCache()`, such as `getClampToEdge(FilterMode)`.
- World to screen: `gameRenderer.mainCamera()` has `position()`, `isInitialized()` and `getViewRotationProjectionMatrix(new Matrix4f())`. `GameRenderer#projectPointToScreen` mirrors points behind the camera, so check `w` yourself: see `ScreenProjection`.
- Average color of a block: `getModelManager().getBlockStateModelSet().get(state).collectParts(...)`, then `BakedQuad#materialInfo()` for the sprite and tint index, and `sprite.contents().getOriginalImage()`. Fluids are in `getFluidStateModelSet()`. See `BlockPalette`.
- `BlockPos#getCenter()` is gone: use `Vec3.atCenterOf(pos)`.

## Block entity renderers and sounds

- `EntityRenderersEvent.RegisterRenderers` is gone. Use `DependentDeferredRegister.createBlockEntityRenderers(MOD_ID)` and `registerRenderer(holder, provider)`, where the block entity type is a `DeferredHolder`. Model layers still use `EntityRenderersEvent.RegisterLayerDefinitions`.
- `BlockEntityRenderer<T, S>` works in two steps: `extractRenderState` copies what it needs into a `BlockEntityRenderState`, and `submit` sends the model to a `SubmitNodeCollector`. See `WeathervaneRenderer`.
- `SoundDefinitionsProvider` takes only the `PackOutput`.
- Entity renderers and menu screens are registered the same way, through their client registries: see `ContentRenderers`. An `EntityRenderer<T, S>` also splits into `extractRenderState` and `submit`: see `CargoSledRenderer`.
- A looping `AbstractTickableSoundInstance` with `delay = 0` repeats without a gap only if its file is not streamed. Override `canStartSilent()` to start at volume 0.
- In tests, `JOrbisAudioStream` decodes `.ogg` files without an audio device.

## Items and data components

- `ItemStackTemplate` is the immutable `ItemStack` used in recipes, loot and codecs. Convert with `create()` and `ItemStackTemplate.fromNonEmptyStack(stack)`. Both implement `ItemInstance`.
- Components are bound to the `Holder` when data loads. For values that depend on datapack registries, use `Item.Properties#delayedComponent` or `delayedHolderComponent`.
- Registration: `DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID)` with `registerComponentType(name, builder -> ...)`.
- `Item#appendHoverText` also takes a `TooltipDisplay`, and a `Consumer<Component>` instead of the list.
- Fuel, composting and villager food are components: `COOKING_FUEL`, `COMPOSTABLE`, `VILLAGER_FOOD`. Read burn time with `ResolvableInt.getFromItem(..., CookingFuel::burnTime)`.

## Registries

- `DeferredRegister.Blocks#registerBlock` and `Items#registerItem` set the ID on the `Properties`. With plain `register`, call `setId` yourself.
- `SoundType` → `BlockSoundSet`, a datapack registry: `Block.Properties#sound(ResourceKey<BlockSoundSet>)`.
- Create a `BlockEntityType` with `new BlockEntityType<>(factory, Set.of(block))`; there is no builder.
- Data map lookup: `stack.typeHolder().getData(type)`.
- Cauldrons: `RegisterCauldronInteractionEvent.Interaction` with the ID `minecraft:water`. A custom cauldron first registers its own in `RegisterCauldronInteractionEvent.Dispatcher`.
- **The heightmap follows tags, not block shape.** Only blocks in `minecraft:blocks_motion_no_leaves` stop rain, snow and wind; `forceSolidOn` is not enough. `ModTags` includes every mod block except plants, so exclude new plants too.
- `PushReaction` has `PUSH_PULL`, `PUSH`, `POPPED`, `IMMOVEABLE` and `IGNORE_ENTITY`; `BLOCK` and `DESTROY` are gone.
- To use a vanilla block entity in a custom block, add the block in `BlockEntityTypeAddBlocksEvent`.
- Tanks and inventories for pipes: `FluidStacksResourceHandler` and `ItemStacksResourceHandler`, in `Capabilities.Fluid.BLOCK` and `Item.BLOCK`, with `Transaction`. Bucket in hand: `FluidUtil.interactWithFluidHandler`.
- A `DeferredRegister` filled by static fields must be attached to the bus by its own class. A method reference (`Class::method`) does not initialize the class, and registration then fails after `RegisterEvent`.
- `new ItemStack(deferredItem)` is ambiguous: pass `deferredItem.get()`.
- Blocks have no `codec()` or `MapCodec` anymore: a subclass needs only its constructor.
- A tag file with one unknown ID is discarded whole, with only a log message, unless the entry has `"required": false`. A data map skips just the unknown entry.
- `BlockBehaviour.Properties.ofFullCopy` also copies the original's loot table and name, if it set them.
- Deep Freeze IDs: the Frostbite (`minecraft:frostbite`) drops `minecraft:ice_ball`; the `minecraft:ice_caves` biome has `minecraft:icicle`, `minecraft:packed_ice` and `minecraft:calcite`. `minecraft:brittle_ice` needs Silk Touch.
- Fluids: a single `Fluid` instance represents both source and flow.
- Renderers, menu screens and particles have their own client registries (`BuiltInClientRegistries`).

## SavedData and time

- `SavedDataType<T>(Identifier id, Supplier<T> constructor, Codec<T> codec)`. NBT `save`/`load` is gone.
- `DimensionDataStorage` → `SavedDataStorage`. Global data goes in `server.getDataStorage()`, per-dimension data in `level.getDataStorage()`.
- `getDayTime()` is gone. Use `level.getOverworldClockTime()` or `level.clockManager().getInstance(holder).totalTicks()`. The server changes clocks through `ServerClockManager` (`setTotalTicks`, `addTicks`, `setRate`, `setPaused`).
- The clock rate (`setRate`) is saved with the world, and each call sends a packet to everyone: call it only when the value changes.
- `setPaused` on the clock is what `/time pause` uses, and it is saved too. The vanilla empty-server pause (`pause-when-empty-seconds`) returns from `tickServer` early, so `ServerTickEvent` does not fire during it.
- `BlockEntity` saves with `saveAdditional(ValueOutput)` and loads with `loadAdditional(ValueInput)`.

## Data attachments

- `AttachmentType.Builder#serialize` takes a `MapCodec`: use `CODEC.fieldOf("...")` or `RecordCodecBuilder.mapCodec`.
- Syncing is built in: `.sync(streamCodec)`, `.sync(predicate, streamCodec)` or `.sync(AttachmentSyncHandler)`.
- They work on `Level`, `ChunkAccess`, `Entity` and `BlockEntity`. For `ItemStack`, use data components.
- `setData` marks the chunk as changed. If you mutate the object returned by `getData`, mark it yourself.

## Recipes

- `SpecialRecipeBuilder.special(() -> recipe).save(output, id)` writes any `Recipe`, including custom types. A custom type returns `isSpecial() = true` and `PlacementInfo.NOT_PLACEABLE` to stay out of the recipe book.
- `TransmuteRecipeBuilder` upgrades an item and keeps its components: the `ItemStackTemplate` result is applied over them. It does not match when the result would equal the input, so an upgrade cannot be applied twice.
- The client does not receive recipes, only what the recipe book shows. The server resolves any recipe to items with `Recipe#display()` and `SlotDisplay#resolveForStacks(SlotDisplayContext.fromLevel(level))`.
- Send custom recipe data in `OnDatapackSyncEvent`: it fires on login, with a player, and on `/reload`, without one. On `/reload` it fires before the tags packet.
- `AbstractCraftingMenu#handlePlacement` empties the grid when an ingredient is missing. Check with `StackedItemContents#canCraft` first.
- `RecipeManager.createCheck(type)` caches the last match for a block entity.

## Networking

- A payload is a record implementing `CustomPacketPayload`, with `new CustomPacketPayload.Type<>(Identifier)` and a `StreamCodec`.
- Server → client: `registrar.playToClient(TYPE, CODEC)` in `RegisterPayloadHandlersEvent`, and the handler in `RegisterClientPayloadHandlersEvent`, client only.
- Send with `PacketDistributor` on the server and `ClientPacketDistributor.sendToServer` on the client.

## Commands

- Brigadier's numeric and string arguments are rejected when the tree is built (`Invalid argument type`), which crashes the server. Use `IntegerArgument`, `FloatArgument` and `StringArgument` from `net.minecraft.commands.arguments`.
- Permission: `.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))`.
- Client-only commands: `RegisterClientCommandsEvent`. A `ClickEvent.RunCommand` in the chat reaches them without a confirmation screen.

## Client colors and weather

- No event tells the client that a block changed. `AddSectionGeometryEvent` fires on the main thread when a section is rebuilt, which `MapCapture` uses as the signal. `ChunkEvent.Load` and `Unload` do fire on the client.
- A client-only particle needs no `ParticleType`: create it and call `minecraft.particleEngine.add(...)`, with the sprite from `getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES)`.
- `BlockColor` → `BlockTintSource`, registered in `RegisterColorHandlersEvent.BlockTintSources`. Register a custom `ColorResolver` in `RegisterColorHandlersEvent.ColorResolvers`.
- `LevelRenderer#allChanged` → `minecraft.levelExtractor.allChanged()`, which discards all geometry. To change colors, use `ClientLevel#clearTintCaches()` and `setSectionRangeDirty(...)`.
- Drawn rain comes from `ClientLevel#getPrecipitationAt`; game logic uses `Level#precipitationAt`. They are separate methods.
- Fog: `ViewportEvent.RenderFog` gives direct access to `getFogData()` (`environmentalStart/End`, `skyEnd`, `cloudEnd`) and need not be canceled. Compare `getEnvironment()` with `AtmosphericFogEnvironment` to leave water, lava and Blindness fog alone.
- Weather: `server.setWeatherParameters(clear, rain, raining, thundering)` and `server.getWeatherData()`. It applies to all dimensions, and sleeping clears it. `WeatherData#getRainTime` counts down to the next change; at zero the game flips `raining` and draws a new time on the next tick.

## Entities and equipment

- `EntityTickEvent.Post` fires on both sides. To move an entity only where it is simulated, use `canSimulateMovement()` on the client and `!isClientAuthoritative()` on the server.
- `Mob#getSpawnType()` is saved with the entity but only set by `finalizeSpawn`; offspring have no natural origin.
- `MobSpawnEvent.SpawnPlacementCheck` also fires during terrain generation, on another thread and without a `ServerLevel`: filter by `getSpawnType()`.
- The interval between hits is `damageCooldownTime`; `invulnerableTime` is something else.
- `DamageTypeTags.IS_FALL` includes ender pearls: for real falls, compare with `DamageTypes.FALL`.
- `NeutralMob#stopBeingAngry` also forgets who hurt the mob.
- Armor: `Item.Properties#humanoidArmor(ArmorMaterial, ArmorType)` with a `ResourceKey<EquipmentAsset>`. The asset is generated by a subclass of `EquipmentAssetProvider`.
- `Block#getSignal` → `ownSignal(state, level, pos)`, without a direction. `getAnalogOutputSignal` gained one.
- `EquipmentClientInfo` has a separate layer for babies (`humanoid_baby`, 64×64 texture). `addHumanoidLayers` and `addMainHumanoidLayer` include it.
- Return an item to a player with `getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY)`, which drops it if it does not fit.
- Beds extend `AbstractBedBlock`, and a `BedRule` says when a player can sleep and whether the bed sets the respawn point. The rule comes from an environment attribute of the dimension; override `getBedRule` to change it. A one-block bed keeps `PART = HEAD`.
- Boats: `AbstractBoat#getGroundFriction` is the fraction of speed kept each tick, and zero means airborne. A `BoatItem` finds its entity through `Item.Properties#spawns`.
- A player who sneaks and uses a `Leashable` entity ties to it every mob on their leads. `Leashable.leashableLeashedTo(entity)` lists them.
- A registered `PoiType` maps the block's states by itself.
- `copyOnDeath()` on an attachment also applies when a mob converts, such as a villager to a zombie villager and back.
- Animals driven by a `Brain` still tick `goalSelector`, but `MoveToTargetSink` owns their navigation: a goal must set the `WALK_TARGET` memory instead of calling `moveTo`.

## Villagers

- Trades are datapack registries: `Registries.VILLAGER_TRADE` holds each `VillagerTrade`, and `Registries.TRADE_SET` says how many to draw. Generate them in `GatherDataRegistryEntriesEvent`. See `ModTrades`.
- `ItemCost#equals` compares an `ItemStack` by identity, so two equal trades differ after a reload. Compare `item`, `count` and `components`.
- `Villager#registerBrainGoals` runs from both `makeBrain` and `refreshBrain`: it is the one place to add an activity with `Brain#addActivity`. `makeBrain` runs in the entity constructor, on both sides, so it must not read the config.
- A custom activity stays active until something changes it: only vanilla packages include `UpdateActivityFromSchedule`.
- `InsideBrownianWalk` checks the sky at the floor block, which is always dark, so it also walks villagers outside.

## World generation and biomes

- `BiomeModifier#modify(RegistryAccess, Holder<Biome>, Phase, Builder)` gained the `RegistryAccess`.
- `ConfiguredFeature` and `ConfiguredWorldCarver` are gone: the JSON lives in `worldgen/feature` and `worldgen/carver`.
- Single-block feature: `new SimpleBlockFeature(BlockStateProvider.of(state))`, in `Registries.FEATURE`. Under trees, use `PlacementUtils.HEIGHTMAP_NO_LEAVES`.
- Biome modifiers are generated in `GatherDataRegistryEntriesEvent` with `NeoForgeRegistries.Keys.BIOME_MODIFIERS`. See `ModWorldgen`.
- `BonemealableBlock` methods gained a `BonemealSource`.
- Biome sky color, fog and ambient sound are `EnvironmentAttributes`. Biome temperature and precipitation are still in `ClimateSettings`.

## Recipes, loot and datagen

- `RecipeSerializer` is a record: `new RecipeSerializer<>(mapCodec, streamCodec)`. `Recipe#assemble(input)` no longer takes registries.
- Loot condition and function types are `MapCodec` registries, without `LootItemFunctionType`.
- In loot JSON, a pool uses `condition` (one object), not `conditions` (a list).
- Recipes, loot and datapack registries are generated in `GatherDataRegistryEntriesEvent`; tags, data maps and models in `GatherDataEvent.Client`. See `TerraCoreDatagen`.
- Advancements: `event.advancement(Class::new)` with `AdvancementSubProvider`. It coexists with the advancements that `event.recipe` generates. The tab background is an ID without `textures/` or `.png`.

## Where the official docs are wrong

- They mention `ModConfig.Type.SERVER` and `COMMON`, which no longer exist.
- They mention a `SavedDataType` constructor that takes the `ServerLevel`; the record only accepts a `Supplier` and a `Codec`.
- The `TestData` example omits `dimension` and `padding`. Prefer the short constructors.
- The primer uses `clockManager.getTotalTicks(clock)`; the real call is `getInstance(clock).totalTicks()`.
- The official template sets `neoforge.enabledGameTestNamespaces`, which nothing in NeoForge or FML 13.0.5 reads.

## JUnit

- For a server with datapacks, use `@ExtendWith(EphemeralTestServerProvider.class)` and take `MinecraftServer` as a parameter. It has no levels: `server.overworld()` is null.
- Client codecs work after `ClientBootstrap.bootstrap()`, except `BlockStateModelDispatcher.CODEC`. Game assets are not on the classpath: `AssetPack` reads them from the jar.
- In `AssetIntegrityTest`, items that cannot be crafted go in `isFound`.

## GameTests

- Minecraft's own `@GameTest` annotation is gone; tests are registry entries. This project uses the annotations in `net.neoforged.testframework.gametest`: `static` methods with `@GameTest`, `@EmptyTemplate("9x5x9")` and `@TestHolder(description = "...")`. The description is required.
- To run a subset, pass the selector with the plugin's arguments: `./gradlew runGameTestServer --args="@<repo>/build/moddev/gameTestServerRunProgramArgs.txt --tests terracore_gametest:tests/engineering_*"`.
- `--tests` takes a single selector, with `*` as the only wildcard.
- The GameTest world starts with the `advance_weather` game rule off: turn it on to test the rain cycle.
- **The test world is a desert** (temperature 2.0, no rain). Climate tests must change the biome with `TestBiomes.set`, or they pass without proving anything.
- The GameTest server has the Nether and the End (`FLAT_ALL_DIMENSIONS`): `server.getLevel(Level.END)`. Reading a biome there does not load the chunk.
- The test sky is closed by default: use `@GameTest(skyAccess = true)` for anything that depends on it.
- The test area has barrier walls, which count as windbreaks, and water placed in it flows. Fire only spreads with a player nearby.
- Radiators and reinforced campfires heat beyond the test area: use a separate `batch` and remove them at the end, as in `EngineeringGameTests.clearAtEnd`.
- Disasters affect the whole world: use a separate `batch` and restore the weather as in `DisasterGameTests.restoreWorldAtEnd`. The test mod sets `frequencyMultiplier` to zero so none starts by itself, and disables `giveAlmanacOnFirstJoin` so test players start empty-handed, `pauseWhenEmpty` because most tests have no players, and `wildRegrowthMultiplier` so nothing sprouts in other tests.
- A test that changes the calendar or other global state runs in its own `batch` and restores it with `helper.addEndListener`. One that changes config restores it in a `finally`, because tests in a batch share the server.
- `VitalsPayload` is sent only when a value changes: read the last packet instead of clearing the queue and waiting for another.
- `ExtendedGameTestHelper#blocksBetween` takes sizes, not the end position, and returns absolute positions. For relative ones, use `BlockPos.betweenClosedStream`.
- `helper.useBlock(pos, player, stack, direction)` skips the block's `useItemOn`. Use `player.setItemInHand` and `helper.useBlock(pos, player)`.
- Test players come from `TestPlayers`. In long outdoor tests a survival player dies of cold, heat or thirst: use creative if the player only needs to be present.
- A packet sent to a test player appears in `getOutboundPackets` one tick later: wait with `thenIdle` before reading it.
- A test player takes no damage until `player.connection.markClientLoaded()`. Between two hits, reset `damageCooldownTime`.
- To simulate finishing a meal, use `EventHooks.onItemUseFinish(entity, stack, 0, result)`.
- Trigger random ticks with `state.randomTick(level, pos, random)` instead of waiting. Light is computed on another thread while the test server runs flat out: wait for it with `thenWaitUntil`, not a fixed number of ticks.
- To test a client → server payload through its registered handler: `player.connection.handleCustomPayload(new ServerboundCustomPayloadPacket(payload))`.
- `helper.assertValueEqual` with a null value throws `NullPointerException` and takes down the whole server. For components that may be missing, use `assertTrue`.

## Running a dedicated server

- `runServer` uses `run/server`, which needs an `eula.txt` with `eula=true`.
- Gradle does not forward stdin: send commands over RCON (`enable-rcon`, with `server-ip=127.0.0.1`).
- The whitelist is on by default. For `runClient` to join, use `white-list=false` and `online-mode=false`, only on a local server.
- The server does not load models or client items: look for those errors in the `runClient` log.
