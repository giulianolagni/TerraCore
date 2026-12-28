# Arquitetura do TerraViva

Este documento define onde cada dado vive e como os módulos conversam. As assinaturas da API estão no [CLAUDE.md](CLAUDE.md).

**Estado atual (Fase 1):** o módulo `season` está completo: calendário, duração do dia, efeitos no mundo, cores, comandos e HUD da estação. Os demais módulos têm só a config. As tabelas marcadas como *planejado* são o contrato das próximas fases, não código existente. Ao implementar um item, atualize a tabela.

## Módulos

| Pacote | Responsabilidade | Depende de |
|---|---|---|
| `core` | Registros, attachments, rede e contratos compartilhados | — |
| `config` | Specs do servidor e do cliente | `season` e `client` (só enums) |
| `season` | Calendário, estação atual, duração do dia | `core` |
| `climate` | Temperatura ambiente, umidade, vento, precipitação | `season` |
| `shelter` | Ambientes fechados, isolamento, fontes de calor | `core` |
| `thermal` | Temperatura corporal do jogador | `climate`, `shelter` |
| `food` | Deterioração, conservação, nutrição | `climate` |
| `agriculture` | Crescimento, solo, irrigação, geada | `season`, `climate` |
| `forge` | Aquecimento e têmpera de metais | `core` |
| `disaster` | Agenda e execução de desastres | `season`, `climate` |
| `ecology` | Populações, migração, vegetação | `season`, `climate` |
| `health` | Sede, doenças, ferimentos | `thermal`, `food` |
| `client` | HUD, telas, partículas, handlers de rede | todos |
| `command` | Comandos `/terraviva` | todos |

Regras:

- As dependências seguem só o sentido da tabela. Um módulo consulta o outro por uma API estática pequena, como "temperatura ambiente nesta posição", e nunca lê o attachment alheio diretamente.
- Um módulo desativado responde com um valor neutro. Assim `thermal` funciona com `climate` desligado, usando a temperatura base do bioma.
- Nenhum pacote comum importa `net.minecraft.client`. O ponto de entrada do cliente é `TerraVivaClient`, com `dist = Dist.CLIENT`.

## Onde guardar cada dado

| O dado pertence a | Mecanismo |
|---|---|
| Uma pilha de itens | DataComponent |
| Um chunk, uma dimensão, um jogador ou uma entidade | Data Attachment |
| O mundo inteiro, em todas as dimensões | `SavedData` em `server.getDataStorage()` |
| Uma regra ajustável | Config |
| Um valor por bloco, item ou bioma que datapacks devem poder mudar | Data map do NeoForge |

## DataComponents (planejado)

São records imutáveis com `Codec` (disco) e `StreamCodec` (rede), registrados em `core` por `DeferredRegister.createDataComponents`.

| Id | Conteúdo | Módulo |
|---|---|---|
| `terraviva:freshness` | Instante de criação e deterioração acumulada | `food` |
| `terraviva:preservation` | Métodos aplicados: salgado, defumado, seco | `food` |
| `terraviva:metal_heat` | Temperatura e instante da última medição | `forge` |
| `terraviva:forge_quality` | Qualidade e bônus do item forjado | `forge` |
| `terraviva:insulation` | Isolamento contra frio e calor | `thermal` |
| `terraviva:water_content` | Volume e pureza da água em recipientes | `health` |

- **O estado é calculado sob demanda.** `freshness` e `metal_heat` guardam um instante e derivam o valor atual ao ler. Atualizar o componente a cada tick causaria tráfego de rede e animação do item na mão.
- **O instante é arredondado.** Pilhas com componentes diferentes não se juntam; arredondar a criação para blocos de algumas horas do jogo mantém os alimentos empilháveis.

## Data Attachments (planejado)

Registrados em `NeoForgeRegistries.ATTACHMENT_TYPES`. "Persistente" usa `serialize(MapCodec)`; "sincronizado" usa `sync(...)`.

| Alvo | Id | Conteúdo | Persistente | Sincronizado |
|---|---|---|---|---|
| Chunk | `terraviva:seasonal_mud` (**implementado**) | Lama da primavera e o bloco original de cada posição | sim | não |
| Chunk | `terraviva:soil` | Nutrientes e umidade por posição de cultivo | sim | não |
| Chunk | `terraviva:ecology` | População e vegetação da região | sim | não |
| Chunk | `terraviva:climate_cache` | Temperatura e umidade base calculadas | não | não |
| Level | `terraviva:weather` | Vento, frente de precipitação, anomalia térmica | sim | todos na dimensão |
| Level | `terraviva:disasters` | Desastres ativos e próximo agendamento | sim | não |
| Jogador | `terraviva:body_temperature` | Temperatura corporal e umidade das roupas | sim | só o próprio jogador |
| Jogador | `terraviva:vitals` | Sede, doenças e ferimentos | sim | só o próprio jogador |
| Jogador | `terraviva:nutrition` | Histórico recente da dieta | sim, com `copyOnDeath` | só o próprio jogador |
| Jogador | `terraviva:shelter` | Resultado da última varredura do ambiente | não | só o próprio jogador |

- `body_temperature` e `vitals` voltam ao padrão após a morte; só `nutrition` usa `copyOnDeath`.
- Os attachments são records imutáveis trocados com `setData`, que já marca o chunk como alterado e dispara a sincronização.
- Para enviar só ao dono, o predicado de `sync` é `(holder, player) -> holder == player`.

## Estações (implementado)

### Calendário

`terraviva:calendar` (`CalendarData`) guarda a diferença entre o calendário e o relógio do Overworld. A data é sempre derivada de `getOverworldClockTime()`, então dormir e `/time` continuam coerentes. Os comandos do mod mudam só a diferença, sem afetar a Lua nem a dificuldade regional.

- A conta é em ticks (`SeasonDate`), para que as 12 fases existam mesmo com estações de um dia.
- Se `daysPerSeason` muda, o calendário é convertido e mantém a posição no ano.
- `Seasons.get(level)` é a API para os outros módulos. Devolve `SeasonState.INACTIVE` com o módulo desligado e em dimensões sem céu ou que não seguem o relógio do Overworld.

### Duração do dia

`SolarCycle` muda a velocidade do relógio ao nascer e ao pôr do sol. O ciclo completo sempre leva 24000 ticks reais; com o multiplicador padrão, o dia vai de 37,5% (meio do inverno) a 62,5% (meio do verão).

A velocidade é salva com o mundo pelo jogo. Por isso o mod a devolve a 1 quando o servidor para ou o módulo é desligado, e grava uma marca para restaurá-la após uma queda. Com `dayLengthVariationMultiplier` em 0, o relógio fica livre para `/time rate`.

### Efeitos na superfície

`SurfaceScheduler` percorre em rodízio os chunks ativos e `SurfaceUpdater` aplica a estação a uma coluna. O teto por tick é `surfaceUpdatesPerTick`, para o servidor inteiro. Uma coluna é visitada várias vezes por dia, então chunks recém-carregados se ajustam sozinhos em cerca de um dia, sem compensação de tempo.

| Efeito | Regra |
|---|---|
| Temperatura | A do bioma mais a variação da estação; congela abaixo de 0,15. O bioma nunca é alterado, porque a geração de mundo o consulta |
| Primavera | Lugares que não são frios por natureza nunca ficam abaixo do congelamento, então o degelo começa no primeiro dia, devagar |
| Biomas sem gelo sazonal | Oceanos, quentes, glaciais (`c:is_icy`, `c:is_aquatic_icy`) e subterrâneos, como `ice_caves` |
| Degelo | Só `minecraft:ice` com contenção em volta e `minecraft:snow`, sempre no topo da coluna. Gelo compactado, azul e quebradiço nunca derretem |
| Biomas naturalmente nevados | Acumulam mais no inverno e perdem só esse excesso |
| Lama | Solo úmido na chuva da primavera, até 40 blocos por chunk. O bloco original fica em `seasonal_mud` e volta ao secar |
| Poças | No verão, até 3 blocos de água rasa sobre solo natural, longe de plantações, rios, oceanos e pântanos |

### Mixins

| Classe | Motivo |
|---|---|
| `LevelMixin`, `ClientLevelMixin`, `ServerLevelMixin` | A chuva vira neve onde a estação esfriou o bioma: na lógica, no desenho e nos caldeirões |
| `BiomeInvoker` | Lê a temperatura corrigida pela altitude, que é privada |

### Cliente

- `SeasonalColors` registra `ColorResolver` próprios para grama, folhas e bétula. Abeto, selva, acácia e mangue não mudam. A cor avança em 96 passos por ano, e os chunks são redesenhados aos poucos.
- `AutumnLeaves` solta folhas e alterna calmaria e rajadas de vento.
- `SeasonHud` mostra a estação e a data.

## Rede

O estado do jogador e da dimensão viaja pela sincronização dos attachments. Pacotes próprios cobrem só o que não é um attachment:

| Payload | Direção | Quando |
|---|---|---|
| `terraviva:season_sync` (**implementado**) | servidor → cliente | Login e mudança de dia, fase ou config da estação |
| `terraviva:disaster_warning` | servidor → cliente | Início do aviso |
| `terraviva:disaster_effect` | servidor → cliente | Tremor, som e partículas para jogadores próximos |
| `terraviva:forge_strike` | cliente → servidor | Golpe do martelo na bigorna |

- Cada módulo registra os próprios payloads em `RegisterPayloadHandlersEvent`, com a versão de `core.TerraVivaNetwork`. Mude a versão a cada quebra de formato.
- Os handlers do cliente ficam em `client` e são registrados por `RegisterClientPayloadHandlersEvent`.
- O servidor valida todo pacote recebido: distância, item na mão, taxa de envio e módulo ativado.

## Blocos, itens e entidades (planejado)

Cada módulo tem os próprios `DeferredRegister`, no namespace `terraviva`, e os liga ao barramento no seu método `register`, chamado pelo construtor de `TerraViva`. Assim `core` não depende dos módulos.

| Módulo | Blocos | Itens | Entidades |
|---|---|---|---|
| `season` | Calendário de parede | Calendário | — |
| `climate` | Estação meteorológica | Termômetro | — |
| `food` | Defumador, varal de secagem, câmara fria | Sal, alimentos conservados | — |
| `agriculture` | Composteira de solo, aspersor | Fertilizantes, medidor de solo | — |
| `forge` | Forja, bigorna de forja, tanque de têmpera | Martelo, tenaz, peças de metal | — |
| `disaster` | — | — | Tornado |
| `thermal` | — | Roupas de frio e de calor | — |
| `health` | Filtro de água | Cantil, bandagens, remédios | — |

- **Registros nunca dependem da config.** Ids diferentes entre cliente e servidor impedem a conexão. Um módulo desativado mantém os blocos e itens e só desliga o comportamento.
- Isolamento de materiais, calor emitido, validade e estação de cultivo ficam em data maps. Assim datapacks dão suporte a outros mods sem código.
- Receitas, loot, tags e modelos são gerados por `runData` em `src/generated/resources`.

## Configuração (implementado)

| Classe | Tipo no FML | Arquivo | Seções |
|---|---|---|---|
| `ServerConfig` | `SYNCED` | `terraviva-synced.toml` | `season`, `climate`, `shelter`, `food`, `agriculture`, `forge`, `disaster`, `thermal`, `ecology`, `health` |
| `ClientConfig` | `CLIENT` | `terraviva-client.toml` | `hud`, `visual` |

- `SYNCED` é o tipo que substituiu `SERVER`: o servidor decide e o NeoForge envia os valores aos clientes.
- Cada seção é uma classe em `config.section` que herda o toggle `enabled` de `ConfigSection`. Uso: `ServerConfig.INSTANCE.food.spoilageRateMultiplier.getAsDouble()`.
- O padrão dos multiplicadores é `1.0`, o comportamento planejado do módulo. A exceção é `agriculture.outOfSeasonGrowthMultiplier`, um fator de 0 a 1.
- Têm efeito hoje as opções de `season`, `hud` (posição e `showSeason`) e `visual` (exceto `cameraShakeMultiplier`). As demais esperam o módulo correspondente.
- A tela de config do NeoForge está registrada em `TerraVivaClient`.

Para criar uma opção: declare o campo na seção, acrescente nome e `.tooltip` nos dois idiomas e rode os testes.

## Desempenho

- Nenhum módulo percorre todos os chunks ou entidades a cada tick. O trabalho periódico usa os intervalos da config e é distribuído entre os ticks.
- `shelter` limita as varreduras por tick (`maxScansPerTick`) e o volume (`maxRoomVolume`), e reaproveita o último resultado.
- O mod nunca carrega chunks. Quando o efeito depende do tempo decorrido, o chunk é compensado ao ser carregado.

## Testes

| Tipo | Local | Cobre |
|---|---|---|
| JUnit | `src/test` | Fórmulas, codecs, config e traduções |
| JUnit com servidor | `src/test`, com `EphemeralTestServerProvider` | Carregamento de config, datapacks e registros |
| GameTest | `src/gametest`, mod `terraviva_gametest` | Comportamento no mundo: blocos, entidades, ticks |

Fórmulas ficam em métodos puros, sem `Level` nem config nos parâmetros, para serem testadas no JUnit.
