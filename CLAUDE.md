# TerraCore

Mod de realismo e estações para Minecraft Java Edition. O desenho dos sistemas está em [ARCHITECTURE.md](ARCHITECTURE.md).

## Regras de ouro

1. **Nunca assuma a API da 1.21.1.** Antes de usar uma classe do Minecraft, NeoForge ou FML, consulte a assinatura real com os comandos abaixo.
2. **Os fontes locais valem mais que qualquer documentação.** A doc oficial do NeoForge e os primers estão desatualizados em alguns pontos (veja "Onde a doc erra").
3. **Sem TODOs, stubs ou placeholders.** Um sistema só entra no código quando funciona; o que é plano fica no ARCHITECTURE.md.
4. **Rode todos os testes antes de concluir:** `build` e `runGameTestServer`. O `build` sozinho não executa os GameTests.
5. **Ao fim de cada fase, grave `reports/fase_X.txt`** com no máximo 15 linhas, neste formato:

   ```
   STATUS: PASS (ou FAIL)
   COMMIT: <hash>
   BUILD_TESTS: <resumo de 1 linha>
   ITENS_ENTREGUES: <resumo de 3-5 linhas>
   ERROS_OU_PENDENCIAS: <nenhum ou resumo curto>
   ```

   Faça o commit da fase primeiro, para ter o hash, e versione o relatório em um commit separado.

## Versões fixadas

| Item | Versão | Onde muda |
|---|---|---|
| Minecraft | 26.4.1 | `gradle.properties` |
| NeoForge | 26.4.1.7-beta | `gradle.properties` |
| NeoForge testframework | 26.4.1.7-beta (igual ao NeoForge) | `gradle.properties` |
| ModDevGradle | 2.0.152 | `build.gradle` |
| FancyModLoader (FML) | 13.0.5 (vem com o NeoForge) | — |
| Gradle | 9.2.1 (wrapper) | `gradle/wrapper/gradle-wrapper.properties` |
| JUnit | 5.14.5 | `gradle.properties` |
| JDK | Temurin 25 (toolchain 25) | `build.gradle` |

## JDK 25 e build

O `JAVA_HOME` do usuário aponta para o JDK 17 de propósito, por causa de outros projetos. **Não altere o `JAVA_HOME` do usuário nem o do sistema** (nada de `setx`). Defina-o só na sessão, no mesmo comando do Gradle:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot'; .\gradlew.bat build runGameTestServer --continue
```

```bash
JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot' ./gradlew build runGameTestServer --continue
```

Se a pasta não existir mais, o JDK foi atualizado: procure `jdk-25*` em `C:\Program Files\Eclipse Adoptium` e corrija este arquivo.

| Tarefa | O que faz |
|---|---|
| `build` | Compila, roda o JUnit e gera o jar em `build/libs/` |
| `test --rerun` | Roda o JUnit ignorando o cache |
| `runGameTestServer` | Sobe um servidor, roda os GameTests e encerra |
| `runClient` / `runServer` | Abre o jogo / servidor dedicado |
| `runData` | Datagen, com saída em `src/generated/resources` |

### Smoke test do servidor

- `runServer` usa `run/server`, que precisa de um `eula.txt` com `eula=true`.
- O stdin não chega ao servidor pelo Gradle: envie comandos por RCON (`enable-rcon`, com `server-ip=127.0.0.1`).
- A whitelist vem ligada. Para o `runClient` entrar, use `white-list=false` e `online-mode=false`, só em servidor local.
- O servidor não carrega modelos nem client-items: confira esses erros no log do `runClient`.

### Texturas

Nunca edite os PNG à mão: mude `tools/generate_assets.py` e rode-o. Ele precisa do Pillow, que fica em um ambiente virtual ignorado pelo Git.

```bash
python -m venv .gradle/venv && .gradle/venv/Scripts/python -m pip install -r tools/requirements.txt   # uma vez
.gradle/venv/Scripts/python tools/generate_assets.py                                                   # grava o que mudou
.gradle/venv/Scripts/python tools/generate_assets.py --check                                           # só confere
.gradle/venv/Scripts/python tools/generate_assets.py --sheet build/itens.png --only item/ --cell 96    # folha ampliada
```

### Tarefas em paralelo

Passe as tarefas em uma única invocação: o configuration cache as executa em paralelo. Dois `gradlew` simultâneos no mesmo projeto disputam locks.

## Onde estão os fontes reais

O jogo não é mais ofuscado, então os nomes são os oficiais. O NeoForge **não** está dentro dos jars `minecraft-patched`.

| Conteúdo | Caminho |
|---|---|
| Minecraft com patches do NeoForge (classes) | `build\moddev\artifacts\minecraft-patched-26.4.1.7-beta.jar` |
| Minecraft com patches do NeoForge (fontes) | `build\moddev\artifacts\minecraft-patched-26.4.1.7-beta-sources.jar` |
| NeoForge (classes) | `%USERPROFILE%\.gradle\caches\modules-2\files-2.1\net.neoforged\neoforge\26.4.1.7-beta\*\neoforge-26.4.1.7-beta-universal.jar` |
| NeoForge (fontes) | mesma pasta, `neoforge-26.4.1.7-beta-sources.jar` |
| FML: `ModConfig`, `ModContainer`, `@Mod` (só classes) | `%USERPROFILE%\.gradle\caches\modules-2\files-2.1\net.neoforged.fancymodloader\loader\13.0.5\*\loader-13.0.5.jar` |
| testframework (só classes) | `%USERPROFILE%\.gradle\caches\modules-2\files-2.1\net.neoforged\testframework\26.4.1.7-beta\*\testframework-26.4.1.7-beta.jar` |

`gradlew clean` apaga `build\moddev`. Para recriar: `gradlew createMinecraftArtifacts`.

### Preparar a consulta (uma vez)

Extrai os fontes para `.gradle\mc-src`, que é ignorado pelo Git e sobrevive ao `clean`:

```powershell
$src = '.gradle\mc-src'; New-Item -ItemType Directory -Force $src | Out-Null
$neo = (Get-ChildItem "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1\net.neoforged\neoforge\26.4.1.7-beta" -Recurse -Filter '*-sources.jar').FullName
tar -xf 'build\moddev\artifacts\minecraft-patched-26.4.1.7-beta-sources.jar' -C $src
tar -xf $neo -C $src
```

### Consultar

```powershell
# Achar uma classe pelo nome
Get-ChildItem .gradle\mc-src -Recurse -Filter 'ItemStackTemplate.java' | Select-Object -ExpandProperty FullName

# Buscar uso ou assinatura nos fontes
Get-ChildItem .gradle\mc-src\net\neoforged -Recurse -Filter *.java | Select-String 'RegisterHudLayersEvent' | Select-Object -First 10

# Assinaturas públicas de uma classe do Minecraft
$jdk = 'C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot\bin'
& "$jdk\javap.exe" -cp 'build\moddev\artifacts\minecraft-patched-26.4.1.7-beta.jar' net.minecraft.world.item.ItemStackTemplate

# Classe do FML, que não tem fontes no cache (classe interna usa $, entre aspas simples)
$fml = (Get-ChildItem "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1\net.neoforged.fancymodloader\loader" -Recurse -Filter 'loader-13.0.5.jar').FullName
& "$jdk\javap.exe" -cp $fml 'net.neoforged.fml.config.ModConfig$Type'

# Listar o conteúdo de um jar
& "$jdk\jar.exe" tf 'build\moddev\artifacts\minecraft-patched-26.4.1.7-beta.jar' | Select-String 'world/clock'
```

Os dados vanilla (receitas, loot, biomas) ficam em `.gradle\mc-src\data\minecraft`. Use-os como modelo de formato JSON.

## Mudanças 1.21.1 → 26.4.1

Tudo aqui foi conferido nos fontes da 26.4.1. A lista não é completa.

### Nomes gerais
- `ResourceLocation` → `net.minecraft.resources.Identifier`.
- `ChunkPos` é um record: use `x()` e `z()`.
- Os `EntityType` vanilla ficam em `EntityTypes`. Há chaves prontas em `BlockIds`, `ItemIds` e `EntityTypeIds`.
- `Level#random` é protegido: use `level.getRandom()`.
- `Mth.clamp` não existe: use `Math.clamp`.
- Itens e blocos coloridos ou de cobre são coleções: `Items.WOOL.white()`, `Blocks.COPPER_BLOCK.weathering().unaffected()`.
- Tags comuns a blocos e itens (`CHESTS`, `BARRELS`, `GLASS_PANES`) ficam em `Tags.BlockItems.X`, com `.block()` e `.item()`.

### Config
- `ModConfig.Type` tem `LOCAL`, `CLIENT`, `SYNCED` e `STARTUP`. **`SERVER` virou `SYNCED` e `COMMON` virou `LOCAL`.**
- Os arquivos são `terracore-synced.toml` e `terracore-client.toml`. As chaves da tela usam `terracore.configuration.section.terracore.synced.toml`.
- Valores `SYNCED` só existem a partir do início do servidor; ler antes lança `IllegalStateException`. `gameRestart()` não é permitido neles.

### GUI e HUD
- `GuiGraphics` → `GuiGraphicsExtractor`. `render*`/`draw*` viraram `extract*`: `Screen#extractRenderState(GuiGraphicsExtractor)`, sem mouse nem partial tick nos parâmetros. Use `graphics.mouseX()`, `mouseY()` e `partialTicks()`.
- `drawString` → `text`, `drawCenteredString` → `centeredText`, `renderOutline` → `outline`, `hLine` → `horizontalLine`, `renderItem` → `item`.
- `blit` e `blitSprite` recebem um `GuiPipeline` (ex.: `GuiPipeline.TEXTURED`), de `net.minecraft.client.gui`. `pose()` é uma `Matrix3x2fStack` 2D.
- HUD: `RegisterHudLayersEvent`, `HudLayer#render(GuiGraphicsExtractor)` e `VanillaHudLayers`. **Os antigos `RegisterGuiLayersEvent`, `LayeredDraw.Layer` e `VanillaGuiLayers` não existem.**
- `Minecraft#screen` → `minecraft.gui.screen()`. O HUD vanilla fica em `minecraft.gui.hud`; some a altura da sua barra em `rightHeight` ou `leftHeight`.

- Abrir uma tela: `minecraft.gui.setScreen(tela)`. `LocalPlayer#openItemGui` só atende o livro de escrever: um item com tela própria precisa de um gancho do cliente, como `AlmanacItem.setScreenOpener`.
- Botão próprio: `AbstractButton#extractContents` e `onPress(InputWithModifiers)`. Texto que rola: `AbstractTextAreaWidget`, com `getInnerHeight()` e `extractContents`, já recortado e deslocado.
- Parte de um sprite: `blitSprite(pipeline, id, larguraSprite, alturaSprite, texX, texY, x, y, largura, altura, cor)`. A opacidade é um `float` no fim da versão simples ou `ARGB.white(alfa)`.

### Itens e DataComponents
- `ItemStackTemplate` é a versão imutável de `ItemStack`, usada em receitas, loot e codecs. Converta com `create()` e `ItemStackTemplate.fromNonEmptyStack(stack)`. As duas implementam `ItemInstance`.
- Componentes são ligados ao `Holder` no carregamento dos dados. Para valores que dependem de registros de datapack, use `Item.Properties#delayedComponent` ou `delayedHolderComponent`.
- Registro: `DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID)` com `registerComponentType(nome, builder -> ...)`.
- `Item#appendHoverText` recebe também `TooltipDisplay` e um `Consumer<Component>` no lugar da lista.
- Combustível, compostagem e comida de aldeão são componentes: `COOKING_FUEL`, `COMPOSTABLE`, `VILLAGER_FOOD`. A duração do combustível é lida com `ResolvableInt.getFromItem(..., CookingFuel::burnTime)`.

### Registros
- `DeferredRegister.Blocks#registerBlock` e `Items#registerItem` definem o id nas `Properties`. Ao registrar com `register`, chame `setId` por conta própria.
- `SoundType` → `BlockSoundSet`, registro de datapack: `Block.Properties#sound(ResourceKey<BlockSoundSet>)`.
- `BlockEntityType` é criado com `new BlockEntityType<>(fábrica, Set.of(bloco))`, sem builder.
- Data map: `stack.typeHolder().getData(tipo)`.
- Caldeirão: `RegisterCauldronInteractionEvent.Interaction`, com o id `minecraft:water`. Um caldeirão próprio registra antes o seu em `RegisterCauldronInteractionEvent.Dispatcher`.
- **O mapa de altura segue tags, não a forma do bloco.** Só o que está em `minecraft:blocks_motion_no_leaves` barra chuva, neve e vento; `forceSolidOn` não basta. `ModTags` inclui todos os blocos do mod, menos as plantas: exclua as novas também.
- `PushReaction` tem `PUSH_PULL`, `PUSH`, `POPPED`, `IMMOVEABLE` e `IGNORE_ENTITY`; `BLOCK` e `DESTROY` não existem mais.
- Para usar uma entidade de bloco do jogo em um bloco próprio, acrescente-o em `BlockEntityTypeAddBlocksEvent`.
- Tanques e inventários para tubos: `FluidStacksResourceHandler` e `ItemStacksResourceHandler`, em `Capabilities.Fluid.BLOCK` e `Item.BLOCK`, com `Transaction`. Balde na mão: `FluidUtil.interactWithFluidHandler`.
- Um `DeferredRegister` preenchido por campos estáticos precisa ser ligado ao barramento pela própria classe. Uma referência a método (`Classe::metodo`) não a inicializa, e o registro falha depois do `RegisterEvent`.
- `new ItemStack(deferredItem)` é ambíguo: passe `deferredItem.get()`.
- `BlockBehaviour.Properties.ofFullCopy` copia também a loot table e o nome do original, se ele os tiver definido.
- Fluidos: uma única instância de `Fluid` representa fonte e fluxo.
- Renderers, telas de menu e partículas têm registros próprios do cliente (`BuiltInClientRegistries`).

### SavedData e tempo
- `SavedDataType<T>(Identifier id, Supplier<T> construtor, Codec<T> codec)`. Não há mais `save`/`load` com NBT.
- `DimensionDataStorage` → `SavedDataStorage`. Dados globais vão em `server.getDataStorage()`; dados por dimensão, em `level.getDataStorage()`.
- `getDayTime()` não existe. Use `level.getOverworldClockTime()` ou `level.clockManager().getInstance(holder).totalTicks()`. O servidor altera os relógios com `ServerClockManager` (`setTotalTicks`, `addTicks`, `setRate`, `setPaused`).
- A velocidade do relógio (`setRate`) é salva com o mundo, e cada chamada envia um pacote a todos: só chame quando o valor mudar.
- `BlockEntity` salva com `saveAdditional(ValueOutput)` e carrega com `loadAdditional(ValueInput)`.

### Data Attachments
- `AttachmentType.Builder#serialize` recebe um **`MapCodec`**: use `CODEC.fieldOf("...")` ou `RecordCodecBuilder.mapCodec`.
- A sincronização é nativa: `.sync(streamCodec)`, `.sync(predicado, streamCodec)` ou `.sync(AttachmentSyncHandler)`.
- Funcionam em `Level`, `ChunkAccess`, `Entity` e `BlockEntity`. Em `ItemStack`, use DataComponents.
- `setData` marca o chunk como alterado. Se mutar o objeto obtido com `getData`, marque você mesmo.

### Rede
- O payload é um record que implementa `CustomPacketPayload`, com `new CustomPacketPayload.Type<>(Identifier)` e um `StreamCodec`.
- Servidor → cliente: `registrar.playToClient(TYPE, CODEC)` em `RegisterPayloadHandlersEvent` e o handler em **`RegisterClientPayloadHandlersEvent`**, só no cliente.
- Envio: `PacketDistributor` no servidor e `ClientPacketDistributor.sendToServer` no cliente.

### Comandos
- Os argumentos numéricos e de texto do Brigadier são rejeitados ao montar a árvore (`Invalid argument type`), o que derruba o servidor. Use os de `net.minecraft.commands.arguments`: `IntegerArgument`, `FloatArgument`, `StringArgument`.
- Permissão: `.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))`.

### Cores e clima no cliente
- Uma partícula só do cliente dispensa `ParticleType`: crie-a e use `minecraft.particleEngine.add(...)`, com o sprite de `getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES)`.
- `BlockColor` → `BlockTintSource`, registrado em `RegisterColorHandlersEvent.BlockTintSources`. Para usar um `ColorResolver` próprio, registre-o em `RegisterColorHandlersEvent.ColorResolvers`.
- `LevelRenderer#allChanged` → `minecraft.levelExtractor.allChanged()`, que descarta toda a geometria. Para trocar cores, use `ClientLevel#clearTintCaches()` e `setSectionRangeDirty(...)`.
- A chuva desenhada vem de `ClientLevel#getPrecipitationAt`; a lógica do jogo usa `Level#precipitationAt`. São métodos separados.

- Neblina: `ViewportEvent.RenderFog` dá acesso direto a `getFogData()` (`environmentalStart/End`, `skyEnd`, `cloudEnd`) e não precisa ser cancelado. Compare `getEnvironment()` com `AtmosphericFogEnvironment` para não mexer na de água, lava ou Cegueira.
- Tempo: `server.setWeatherParameters(limpo, chuva, chovendo, trovejando)` e `server.getWeatherData()`. Vale para todas as dimensões, e dormir o limpa.

### Entidades e equipamentos
- `EntityTickEvent.Post` dispara nos dois lados. Para mover uma entidade só onde ela é simulada, use `canSimulateMovement()` no cliente e `!isClientAuthoritative()` no servidor.
- `Mob#getSpawnType()` é salvo com a entidade, mas só é preenchido por `finalizeSpawn`; crias não têm origem natural.
- `MobSpawnEvent.SpawnPlacementCheck` também dispara na geração do terreno, em outra thread e sem `ServerLevel`: filtre por `getSpawnType()`.
- O intervalo entre golpes é `damageCooldownTime`; `invulnerableTime` é outra coisa.
- `DamageTypeTags.IS_FALL` inclui a pérola do End: para quedas de verdade, compare com `DamageTypes.FALL`.
- `NeutralMob#stopBeingAngry` também esquece quem feriu a criatura.
- Armadura: `Item.Properties#humanoidArmor(ArmorMaterial, ArmorType)`, com um `ResourceKey<EquipmentAsset>`. O asset é gerado por uma subclasse de `EquipmentAssetProvider`.
- `Block#getSignal` → `ownSignal(state, level, pos)`, sem direção. `getAnalogOutputSignal` ganhou a direção.
- `EquipmentClientInfo` tem uma camada própria para filhotes (`humanoid_baby`, textura de 64×64). Use `addHumanoidLayers` ou `addMainHumanoidLayer`, que a incluem.
- Devolver um item ao jogador: `getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY)`, que o derruba se não couber.
- Um `PoiType` registrado associa sozinho os estados do bloco.

### Geração de mundo e biomas
- `BiomeModifier#modify(RegistryAccess, Holder<Biome>, Phase, Builder)` ganhou o `RegistryAccess`.
- `ConfiguredFeature` e `ConfiguredWorldCarver` acabaram: o JSON fica em `worldgen/feature` e `worldgen/carver`.
- Feature com um só bloco: `new SimpleBlockFeature(BlockStateProvider.of(state))`, em `Registries.FEATURE`. Sob árvores, use `PlacementUtils.HEIGHTMAP_NO_LEAVES`.
- Biome modifiers são gerados em `GatherDataRegistryEntriesEvent`, com `NeoForgeRegistries.Keys.BIOME_MODIFIERS`. Veja `ModWorldgen`.
- Os métodos de `BonemealableBlock` ganharam um `BonemealSource`.
- Cores do céu, neblina e som ambiente do bioma são `EnvironmentAttributes`. Temperatura e precipitação do bioma continuam em `ClimateSettings`.

### Receitas e loot
- `RecipeSerializer` é um record: `new RecipeSerializer<>(mapCodec, streamCodec)`. `Recipe#assemble(input)` não recebe mais registries.
- Tipos de condição e função de loot são registros de `MapCodec`, sem `LootItemFunctionType`.
- No JSON de loot, o pool usa `condition` (objeto único), não `conditions` (lista).

### Datagen
- Receitas, loot e registros de datapack são gerados em `GatherDataRegistryEntriesEvent`; tags, data maps e modelos, em `GatherDataEvent.Client`. Veja `TerraCoreDatagen`.
- Avanços: `event.advancement(Classe::new)`, com `AdvancementSubProvider`. Convive com os avanços que `event.recipe` gera. O fundo da aba é um id sem `textures/` nem `.png`.
- Rode `runData` depois de mudar algo em `datagen` e versione `src/generated/resources`.

### GameTests
- A anotação `@GameTest` do Minecraft acabou. Os testes são registros (`TEST_FUNCTION`, `TEST_INSTANCE`, `TEST_ENVIRONMENT`).
- Usamos as anotações do testframework do NeoForge, `net.neoforged.testframework.gametest.GameTest`. Veja "Testes".

### Onde a doc erra
- Cita `ModConfig.Type.SERVER` e `COMMON`, que não existem mais.
- Cita um construtor de `SavedDataType` que recebe o `ServerLevel`; o record só aceita `Supplier` e `Codec`.
- O exemplo de `TestData` omite `dimension` e `padding`. Prefira os construtores curtos.
- O primer usa `clockManager.getTotalTicks(clock)`; o real é `getInstance(clock).totalTicks()`.
- O template oficial define `neoforge.enabledGameTestNamespaces`, que nada no NeoForge ou no FML 13.0.5 lê.

## Testes

- **JUnit** (`src/test`): lógica pura e config. Para um servidor com datapacks, use `@ExtendWith(EphemeralTestServerProvider.class)` e receba `MinecraftServer` como parâmetro. Ele não serve para interagir com o mundo.
- `AssetIntegrityTest` falha se um bloco, item, efeito ou roupa novo ficar sem modelo, textura, receita, loot ou nome. O que não se fabrica entra em `isFound`.
- No JUnit, os codecs do cliente funcionam depois de `ClientBootstrap.bootstrap()`, menos `BlockStateModelDispatcher.CODEC`. Os assets do jogo não estão no classpath: `AssetPack` os lê do jar.
- **GameTest** (`src/gametest`): tudo que depende de blocos, entidades ou ticks. É um mod à parte (`terracore_gametest`), que nunca entra no jar final. Crie métodos `static` com `@GameTest`, `@EmptyTemplate("9x5x9")` e `@TestHolder(description = "...")`; a descrição é obrigatória. `ConfigGameTests` é o modelo.
- Para rodar só alguns GameTests, passe o seletor junto com os argumentos do plugin: `./gradlew runGameTestServer --args="@<raiz>/build/moddev/gameTestServerRunProgramArgs.txt --tests terracore_gametest:tests/engineering_*"`. Antes de concluir, rode todos.
- Radiadores e fogueiras reforçadas aquecem além da área do teste: use um `batch` próprio e remova-os ao final, como `EngineeringGameTests.clearAtEnd`.
- `VitalsPayload` só é enviado quando um valor muda: leia o último pacote em vez de limpar a fila e esperar outro.
- Confirme no log de `runGameTestServer` a linha `All N required tests passed`, com N maior a cada teste novo.
- **O mundo dos GameTests é um deserto** (temperatura 2,0, sem chuva). Testes de clima devem trocar o bioma com `TestBiomes.set`, ou passam sem provar nada.
- O céu do teste é fechado por padrão: use `@GameTest(skyAccess = true)` no que depende dele.
- `ExtendedGameTestHelper#blocksBetween` recebe tamanhos, não a posição final, e devolve posições **absolutas**. Para posições relativas, use `BlockPos.betweenClosedStream`.
- **A área do teste tem paredes de barreira**, que contam como quebra-vento, e a água posta nela escorre. Fogo só se espalha com um jogador por perto.
- Um desastre vale para o mundo inteiro: use um `batch` próprio e restaure o tempo como `DisasterGameTests.restoreWorldAtEnd`. O mod de testes zera `frequencyMultiplier`, para nenhum começar sozinho, e desliga `giveAlmanacOnFirstJoin`, para os jogadores de teste virem de mãos vazias.
- `helper.useBlock(pos, player, stack, direction)` pula o `useItemOn` do bloco. Use `player.setItemInHand` e `helper.useBlock(pos, player)`.
- Em testes longos ao ar livre, um jogador em modo de sobrevivência morre de frio, calor ou sede: use o criativo se ele só precisa estar presente.
- Um jogador de teste não sofre dano até `player.connection.markClientLoaded()`. Entre dois golpes, zere `damageCooldownTime`.
- Jogadores de teste vêm de `TestPlayers`. Para simular o fim de uma refeição, use `EventHooks.onItemUseFinish(entity, stack, 0, result)`.
- Dispare ticks aleatórios com `state.randomTick(level, pos, random)` em vez de esperar por eles. A luz é calculada em outra thread e o servidor de testes corre sem pausas: espere por ela com `thenWaitUntil`, e não com um número fixo de ticks.
- `helper.assertValueEqual` com valor nulo lança `NullPointerException` e derruba o servidor inteiro. Para componentes que podem faltar, use `assertTrue`.
- Um teste que muda o calendário ou outro estado global roda em um `batch` próprio e o restaura com `helper.addEndListener`.
- Um teste que altera a config deve restaurar o valor em um `finally`: os testes do mesmo lote compartilham o servidor.

## Convenções

- Java 25, com `@NullMarked` em cada pacote. Documentação e comentários em português; identificadores em inglês.
- Toda opção de config precisa de nome e `.tooltip` em `en_us.json` e `pt_br.json`. O tooltip em inglês repete o comentário do TOML, e o JUnit confere isso.
- Todo comportamento de um módulo verifica `ServerConfig.INSTANCE.<modulo>.isEnabled()`. Registros nunca dependem da config.
- Código comum não referencia classes de `net.minecraft.client`.
- Mixins ficam em `com.terracore.mixin` e só entram onde não há evento do NeoForge. MixinExtras já vem com o NeoForge.
