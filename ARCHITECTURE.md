# Arquitetura do TerraCore

Este documento define onde cada dado vive e como os módulos conversam. As assinaturas da API estão no [docs/neoforge-26.4.md](docs/neoforge-26.4.md).

**Estado atual (Fase 16):** estão completos todos os módulos da tabela. A Fase 9, a primeira da 1.1.0, ligou a umidade e a frequência de precipitação, a brotação em chunks antigos e a pausa com o servidor vazio. A Fase 10 trouxe os sons do ambiente, os efeitos de frio e calor na tela e os instrumentos de parede e de telhado. A Fase 11 trouxe o rebanho no inverno, com o cocho de feno, e a vida nas vilas. A Fase 12 trouxe a panela de ferro, as conservas e as viagens de inverno, com o saco de dormir e o trenó. A Fase 13 trouxe o clima extremo do Nether e do End e o núcleo criogênico. A Fase 14 trouxe o inspetor TerraLens e o guia de receitas TerraRecipes. A Fase 15 trouxe o Atlas, com o minimapa, o mapa do mundo e os marcadores. A Fase 16 abriu o mod a datapacks, com o guia [DATAPACKS.md](DATAPACKS.md), ampliou o almanaque e tornou a revisão dos textos e recursos automática. O que está marcado como *planejado* é o contrato das próximas fases, não código existente. Ao implementar um item, atualize a tabela.

## Módulos

| Pacote | Responsabilidade | Depende de |
|---|---|---|
| `core` | Efeitos de estado, dano, versão da rede, zonas aquecidas, umidade do ar, sons, núcleo criogênico, registro de tendas e trenós (`Landmarks`) e contratos compartilhados | `config` |
| `config` | Specs do servidor e do cliente | `season`, `disaster` e `client` (só enums) |
| `season` | Calendário, estação atual, duração do dia | `core` |
| `climate` | Temperatura ambiente, vento, ciclo da precipitação | `core`, `season` |
| `shelter` | Ambientes fechados, isolamento, fontes de calor | `core` |
| `thermal` | Temperatura corporal do jogador | `climate`, `shelter` |
| `expedition` | Saco de dormir e trenó de carga | `core` |
| `food` | Deterioração, conservação, nutrição, panela e fermentação | `season`, `climate` |
| `agriculture` | Crescimento, estufas, solo, irrigação, geada | `season`, `climate`, `shelter` |
| `forge` | Afiação, aquecimento e têmpera de ferramentas | `core` |
| `disaster` | Previsão e execução dos eventos extremos, equipamentos de clima | `season`, `climate` |
| `engineering` | Fogueira reforçada, forno, roda d'água, caldeira, tubos e radiadores | `season`, `climate`, `shelter`, `thermal` |
| `ecology` | Pressão de caça, comportamento da fauna, plantas silvestres | `season`, `climate`, `agriculture` |
| `livestock` | Estresse do frio no rebanho, cocho de feno | `season`, `climate`, `shelter` |
| `village` | Abrigo dos aldeões nos desastres, trocas da estação, Guardião do Inverno | `season`, `climate`, `disaster` |
| `instrument` | Catavento, calendário e termômetro de parede | `season`, `climate`, `shelter`, `thermal`, `disaster` |
| `almanac` | O livro que explica os sistemas, e a entrega dele | os módulos que descreve |
| `lens` | TerraLens: o que o servidor responde a quem olha para um bloco ou uma criatura | os módulos que descreve |
| `guide` | TerraRecipes: índice de receitas, busca, favoritos, preenchimento da bancada | os módulos que descreve |
| `atlas` | Formato e gravação do mapa, marcadores, compartilhamento, teleporte e a Bússola do Cartógrafo | `core` |
| `health` | Sede, doenças, ferimentos; atualiza as necessidades do jogador e as envia ao cliente | `climate`, `shelter`, `thermal`, `food`, `agriculture` (só a estufa) |
| `client` | HUD, telas, partículas, handlers de rede | todos |
| `command` | Comandos `/terracore` | todos |
| `datagen` | Receitas, loot, tags, data maps e modelos (só em `runData`) | todos |

Regras:

- As dependências seguem só o sentido da tabela. Um módulo consulta o outro por uma API estática pequena, como "temperatura ambiente nesta posição", e nunca lê o attachment alheio diretamente.
- Um módulo desativado responde com um valor neutro. Assim `thermal` funciona com `climate` desligado, usando a temperatura base do bioma.
- Nenhum pacote comum importa `net.minecraft.client`. O ponto de entrada do cliente é `TerraCoreClient`, com `dist = Dist.CLIENT`.

## Onde guardar cada dado

| O dado pertence a | Mecanismo |
|---|---|
| Uma pilha de itens | DataComponent |
| Um chunk, uma dimensão, um jogador ou uma entidade | Data Attachment |
| O mundo inteiro, em todas as dimensões | `SavedData` em `server.getDataStorage()` |
| Regiões maiores que um chunk, que mudam mesmo descarregadas | `SavedData` em `level.getDataStorage()` |
| Uma regra ajustável | Config |
| Um valor por bloco, item ou bioma que datapacks devem poder mudar | Data map do NeoForge |

## DataComponents

São records imutáveis com `Codec` (disco) e `StreamCodec` (rede), registrados pelo próprio módulo com `DeferredRegister.createDataComponents`.

| Id | Conteúdo | Módulo | Estado |
|---|---|---|---|
| `terracore:freshness` | Instante de origem, idade acumulada e ritmo | `food` | implementado |
| `terracore:preservation` | Métodos aplicados: salgado, defumado | `food` | implementado |
| `terracore:insulation` | Isolamento somado à peça pelo forro | `thermal` | implementado |
| `terracore:thermal_charge` | Carga do peitoral climatizado | `thermal` | implementado |
| `terracore:cryogenic` | Marca o peitoral que recebeu o núcleo criogênico | `thermal` | implementado |
| `terracore:water_content` | Goles e pureza da água, e se está gelada | `health` | implementado |
| `terracore:sharpness` | Usos restantes do fio dado no rebolo | `forge` | implementado |
| `terracore:metal_heat` | Temperatura e instante da última medição | `forge` | implementado |
| `terracore:tempering` | Têmpera permanente: água ou óleo | `forge` | implementado |

- **O estado é calculado sob demanda.** `freshness` e `metal_heat` guardam um instante e derivam o valor atual ao ler. Atualizar o componente a cada tick causaria tráfego de rede e animação do item na mão.
- **O instante é arredondado.** Pilhas com componentes diferentes não se juntam; a origem cai em uma grade de 1000 ticks, sempre para mais velho, para que alimentos parecidos continuem empilháveis.

## Data Attachments

Registrados em `NeoForgeRegistries.ATTACHMENT_TYPES`. "Persistente" usa `serialize(MapCodec)`.

| Alvo | Id | Conteúdo | Persistente | Estado |
|---|---|---|---|---|
| Chunk | `terracore:seasonal_mud` | Lama da primavera e o bloco original de cada posição | sim | implementado |
| Jogador | `terracore:body_temperature` | Temperatura corporal, umidade das roupas e estágio | sim | implementado |
| Jogador | `terracore:hydration` | Hidratação, de 0 a 20 | sim | implementado |
| Jogador | `terracore:nutrition` | Reserva de cada grupo de alimentos | sim, com `copyOnDeath` | implementado |
| Jogador | `terracore:shelter` | Última varredura do ambiente e exposição à fumaça | não | implementado |
| Jogador | `terracore:vitals_monitor` | Última amostra do ar e último pacote enviado | não | implementado |
| Chunk | `terracore:soil` | Fertilidade, última cultura e início do descanso de cada terra que difere de uma recém-arada | sim | implementado |
| Entidade de bloco | `terracore:campfire_fuel` | Ticks de fogo da fogueira reforçada, que usa a entidade de bloco da fogueira do jogo | sim | implementado |
| Jogador | `terracore:cold_exposure` | Quanto falta para um resfriado, de 0 a 1 | sim | implementado |
| Animal | `terracore:cold_stress` | Se passa frio; sincronizado com o cliente | não | implementado |
| Animal | `terracore:fed_until` | Tempo de jogo até quando está alimentado | sim | implementado |
| Aldeão | `terracore:seasonal_offers` | Estação e cópia das trocas acrescentadas | sim, com `copyOnDeath` | implementado |
| Jogador | `terracore:almanac_received` | Se já recebeu o almanaque | sim, com `copyOnDeath` | implementado |

- `body_temperature`, `hydration` e `cold_exposure` voltam ao padrão após a morte; só `nutrition` e `almanac_received` usam `copyOnDeath`. Em `seasonal_offers` ele serve ao aldeão que vira zumbi e é curado: a conversão também copia esses attachments.
- Os attachments são records imutáveis trocados com `setData`, que já marca o chunk como alterado.
- O estado do jogador não usa `sync(...)`: ele muda em frações a cada segundo. `VitalsPayload` reúne tudo arredondado e só é enviado quando algum valor visível muda.

## Estações (implementado)

### Calendário

`terracore:calendar` (`CalendarData`) guarda a diferença entre o calendário e o relógio do Overworld. A data é sempre derivada de `getOverworldClockTime()`, então dormir e `/time` continuam coerentes. Os comandos do mod mudam só a diferença, sem afetar a Lua nem a dificuldade regional.

- A conta é em ticks (`SeasonDate`), para que as 12 fases existam mesmo com estações de um dia.
- Se `daysPerSeason` muda, o calendário é convertido e mantém a posição no ano.
- `Seasons.get(level)` é a API para os outros módulos. Devolve `SeasonState.INACTIVE` com o módulo desligado e em dimensões sem céu ou que não seguem o relógio do Overworld.

### Servidor vazio

Com `server.pauseWhenEmpty`, `EmptyServer` para o relógio do Overworld enquanto não há jogadores. O calendário, a previsão dos desastres e a deterioração derivam dele, então param juntos e sem desalinhar os dias; o horário também para. O evento em andamento conta em tempo de jogo, por isso `disaster` o adia um tick a cada tick de pausa. A superfície e a brotação de plantas também esperam.

`CalendarData` grava uma marca quando foi o mod que parou o relógio, como faz com a velocidade dele: ele é solto quando alguém entra, quando o servidor para ou depois de uma queda, e um `/time pause` nunca é desfeito. O jogo tem a própria pausa (`pause-when-empty-seconds`, 60 por padrão), que para o servidor inteiro; esta cobre o tempo até lá e os servidores que a desligam.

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
| Umidade | A lama e as poças secam a 1,5 do ritmo no ar seco e a 0,4 no saturado |

### Mixins

| Classe | Motivo |
|---|---|
| `LevelMixin`, `ClientLevelMixin`, `ServerLevelMixin` | A chuva vira neve onde a estação ou uma nevasca esfriou o bioma: na lógica, no desenho e nos caldeirões. `ServerLevelMixin` também inclui os condensadores na busca por para-raios e impede o gelo e a neve do jogo nas zonas aquecidas |
| `ServerLevelInvoker` | Escolhe o alvo de um raio com as regras do jogo |
| `BiomeInvoker` | Lê a temperatura corrigida pela altitude, que é privada |
| `CompoundContainerAccessor` | Lê as duas metades de um baú duplo, que são privadas, para achar o lugar de cada uma |
| `FarmlandBlockMixin` | Verifica a geada no tick da terra, porque plantas maduras não recebem ticks, resseca a terra em uma seca e aplica `irrigationRadius` |
| `PitcherCropBlockMixin` | A planta-jarro não dispara o `CropGrowEvent` |
| `SheepMixin` | A lã não cresce na ovelha que passa frio |
| `VillagerMixin` | Acrescenta a atividade de abrigo ao cérebro do aldeão e o desconto do Guardião do Inverno aos preços |
| `AbstractVillagerInvoker` | Sorteia trocas de um conjunto do datapack com as regras do jogo |
| `ItemStackMixin` | Gasta o fio e aplica a têmpera no desgaste. O NeoForge só tem evento para armaduras |

### Cliente

- `SeasonalColors` registra `ColorResolver` próprios para grama, folhas e bétula. Abeto, selva, acácia e mangue não mudam. A cor avança em 96 passos por ano, e os chunks são redesenhados aos poucos.
- `AutumnLeaves` solta folhas e alterna calmaria e rajadas de vento.
- O HUD está em "Interface".

## Corpo, abrigo e alimentos (implementado)

`VitalsTicker` (`health`) atualiza cada jogador na ordem das dependências: ar → abrigo → corpo → fumaça → sede → dieta → ferimentos. As regras comuns dos efeitos nocivos, como ignorar criativo e espectador, ficam em `core.Hardship`.

### Temperatura do ar

`Climate.airTemperature` devolve graus Celsius: bioma, altitude, estação, horário, precipitação e sol. Embaixo da terra ela tende a 12 °C. Cavernas com bioma próprio (`c:is_cave`) não têm estação nem horário. `Climate.typicalTemperature` é a versão sem estação, horário e clima, para o que é calculado raramente.

### Nether e End

O ar do Nether fica sempre a `netherTemperature` (50 °C) e o do End, a `endTemperature` (-25 °C), em qualquer bioma, altura e hora. `netherClimateEnabled` e `endClimateEnabled` devolvem cada dimensão à temperatura dos seus biomas. O valor vale também para a água e para o ritmo dos alimentos: um baú no End conserva mais. Abrigos, fogo e zonas aquecidas funcionam lá como no Overworld.

| Proteção | Nether | End |
|---|---|---|
| Nenhuma | Hipertermia | Hipotermia |
| Linho | Fadiga; conforto com suco gelado ou forro de cana | — |
| Suco, chá ou cantil gelados, sozinhos | Evitam só a hipertermia | — |
| Couro | — | Hipotermia |
| Peles | Pioram | Dormência; conforto com forro de lã |
| Traje climatizado com carga | Conforto | Conforto |

### Umidade do ar

`core.Humidity` vai de 0 a 1: a precipitação média do bioma (`downfall`), mais 0,3 enquanto chove, vezes `humidityMultiplier`. A da planície, 0,4, é neutra e não muda nada; com `climate` desligado ela vale em todo lugar. Fica em `core` porque `season` também a consulta.

| Quem lê | Efeito |
|---|---|
| Corpo | Acima de 25 °C, cada grau pesa até 60% a mais no ar úmido. O HUD continua mostrando a temperatura do ar |
| Sede | O calor úmido conta como mais calor; o ar seco soma até 25% |
| Alimentos | O ritmo de um lugar vai de 0,8 a 1,3, pela umidade típica, sem a chuva. No inventário só a config conta |
| Lama e poças | Ver "Efeitos na superfície" |

### Precipitação

`PrecipitationCycle` acelera ou freia a contagem do jogo até a próxima mudança do tempo; os sorteios continuam sendo os dele. Com `precipitationFrequencyMultiplier` em M, a chuva e a neve chegam M vezes mais cedo e duram √M vezes mais. As monções e as nevascas seguem a mesma regra: `ForecastQueue` tem uma frequência por tipo. Em 0 só restam as iniciadas por comando, com a duração normal. Um evento que impõe o próprio tempo chama `hold`, para a contagem dele não ser alterada.

### Temperatura corporal

- O corpo caminha devagar até um equilíbrio (`BodyMath`). Entre 10 °C e 30 °C não há efeito, e a recuperação é três vezes mais rápida que a piora.
- A roupa aproxima o ambiente do conforto sem passar dele. O isolamento vem do data map `terracore:clothing_insulation` ou, sem valor nele, das tags `terracore:clothing/*`, e soma o componente do forro. Estar molhado esfria.
- **Peles** dão 6 °C por peça contra o frio, o dobro do couro, e atrapalham no calor. **Linho** dá 3,5 °C por peça contra o calor.
- **Traje climatizado:** cada peça corrige até 12,5 °C do que o isolamento comum não cobre, no frio e no calor. O gasto é medido em graus vezes segundos e sai do peitoral, que guarda 64000. No conforto não gasta nada. A carga vem de itens do data map `terracore:suit_fuel`, com um clique no inventário, ou de uma caldeira com pressão.
- **Núcleo criogênico no traje:** entra no peitoral pela bancada (`minecraft:crafting_transmute`), que mantém carga, dano e encantamentos, e não sai mais. No calor, cada peça corrige o dobro e gasta a metade; assim, só o peitoral já basta no Nether. No frio nada muda.
- **Comida quente e bebida gelada:** os efeitos `terracore:internal_warmth` e `terracore:internal_cooling`, de `core`, contam como 5 °C de roupa por nível, contra o frio ou contra o calor. `food` os aplica e `thermal` os lê, sem que um dependa do outro.
- São três estágios de frio e três de calor. Só o último fere, e o tipo de dano é próprio.

### Abrigo e fumaça

- `RoomScan` faz uma busca em largura pelo ar, barrada pelas faces cheias da forma de colisão. A tag `terracore:airtight` cobre blocos que vedam sem encher a face, como vidraças.
- Uma célula que vê o céu é uma abertura, e a busca não continua por ela. Um poço vertical conta como chaminé; as demais aberturas, como vão. Acima de 4 chaminés ou 2 vãos, ou do volume máximo, é ar livre. Um poço ou vala sem nenhuma célula coberta também.
- O calor das fontes se dilui pelo volume e pelas aberturas. Ao ar livre, `RadiantHeat` soma só o que está ao alcance de cada fonte: 5 blocos, salvo se o data map disser outro raio.
- A fumaça sai por uma chaminé ou por qualquer abertura 2 blocos acima do fogo; com só uma abertura baixa, fica 30%. A exposição sobe aos poucos, causa tosse a partir de 40% e só fere em 100%.
- Um cômodo varrido serve a todos que estão nele até vencer `scanIntervalTicks`.
- **Tenda portátil:** 3×3 e 2 de altura, armada por um item. Cada bloco guarda no estado qual célula é, então de qualquer um se acha a tenda inteira; só a célula da porta tem entidade de bloco, com o item. A varredura não a conhece: os panos têm faces cheias e barram o ar como qualquer parede. Ela afasta a neve e arma no chão; ao ser desmontada, cai o que se apoiava nela.

### Deterioração

- `SpoilageClock` (`SavedData` `terracore:spoilage_clock`) é um relógio mundial que já embute a estação e a config: anda a 1,5 no meio do verão e a 0,5 no do inverno. Por isso a comida em chunks descarregados envelhece sem ser visitada.
- Cada pilha guarda o próprio ritmo, que depende do lugar (clima típico e porão) e da conservação. Ele é atualizado no inventário a cada 5 segundos e, nos baús, ao abrir e fechar.
- **Porão:** um recipiente da tag `terracore:food_storage` a pelo menos `cellarMinDepth` blocos da superfície e sem luz do céu.
- **Barril de salga** e **defumador** aplicam `preservation` aos itens de `terracore:saltable` e `terracore:smokable`. Os dois métodos se somam.
- **Barril térmico:** o calor de fora não entra (acima de 12 °C, vale 12 °C) e o ritmo ainda cai para 60%, sem gelo nem combustível.
- **Caixa de gelo:** ritmo zero enquanto há gelo, que só derrete quando há o que conservar. Ela não expõe itens a tubos. Com o núcleo criogênico (`cryogenic` no estado do bloco), fica fria sem gelo e não gasta o que houver nela. O núcleo sai agachando com a mão vazia e cai junto com a caixa.
- O que vence vira `spoiled_food`. Pilhas de idade parecida são igualadas pela média, para continuarem empilháveis.

### Panela e fermentação

- `PreparationBlockEntity` serve à panela de ferro e ao barril de fermentação: 4 espaços de ingredientes, 1 de recipiente e 1 de saída. As receitas são do tipo `terracore:preparation`, com o método (`hot`, `cold` ou `fermenting`), até 6 ingredientes em qualquer ordem, o recipiente, o tempo e o resultado. Cada porção gasta um recipiente, e um ingrediente a mais invalida a receita.
- **Panela de ferro:** cozinha sobre um bloco de `terracore:heats_pots` aceso (fogueiras e forno de tijolo) e prepara bebidas geladas fora do fogo. Com o chunk descarregado, o preparo para.
- **Barril de fermentação:** leva de um a três dias, divididos por `fermentationSpeedMultiplier`. O tempo com o chunk descarregado é compensado quando ele volta.
- **Conservas** (`terracore:preserves`): a validade é um ano do calendário, seja qual for a duração das estações, e não vem do data map. Porão, frio e gelo a estendem, como nas outras comidas; o calor a encurta.
- **Efeito das refeições:** o data map `terracore:meal_effects` diz o efeito, o nível e a duração, escalada por `mealEffectDurationMultiplier`. Calor e frescor se anulam, e comida estragada não dá nenhum.

### Sede e nutrição

- Em repouso e clima ameno, a hidratação dura cerca de um dia; correr, o calor e o mal-estar a gastam mais depressa. Só a desidratação total fere.
- Água crua tem 30% de chance de mal-estar. Ferver o cantil ou a garrafa (fornalha, defumador, fogueira) ou usar o filtro de carvão a torna segura.
- Na bancada, um item de `terracore:drink_ice` gela o cantil de água tratada. Cada gole dá o frescor mais fraco por 3 minutos, escalados por `mealEffectDurationMultiplier`. Encher de novo desfaz o gelo.
- Quatro grupos (`terracore:nutrition/*`) têm uma reserva de 0 a 100. Com dois grupos a partir de 30 há mais velocidade; com três, também resistência térmica; com quatro, também regeneração leve. Dieta pobre não tem punição.

### Deep Freeze

O que o mod usa da versão 26.4 do jogo: a bola de gelo (`minecraft:ice_ball`), que só o Frostbite solta, e o pingente (`minecraft:icicle`), que se acha nas cavernas de gelo. Com gelo azul e um diamante, eles formam o núcleo criogênico. Os dois e o gelo quebradiço (`minecraft:brittle_ice`) também servem à caixa de gelo e às bebidas geladas.

## Agricultura (implementado)

### Calendário agrícola

- As tags de bloco `terracore:crops/{spring,summer,autumn,winter}` dizem em que estações cada planta cresce. São tags, e não um data map, porque uma planta pode ter várias estações e datapacks as somam sem repetir valores. A planta fora de todas cresce o ano todo.
- `terracore:crops` lista as plantas controladas e inclui as quatro tags de estação, então pôr uma planta em uma delas basta; todo `CropBlock` conta mesmo sem a tag. `terracore:crops/frost_hardy` lista as que atravessam a geada.
- `CropGrowth` usa o `CropGrowEvent`. Um fator abaixo de 1 anula parte dos sorteios do jogo e um acima de 1 os repete, o que vale para qualquer planta sem conhecer a regra dela. O fator é config × época × fertilidade.
- Fora de época a farinha de osso não funciona nem é gasta.
- As plantas silvestres (`ecology`) entram no calendário pelas mesmas tags.

### Geada

Só no inverno, abaixo de -3 °C, em plantas sobre terra arada com o céu acima. A chance por atualização cresce 2% por grau, até 20%. Um teto opaco protege; um vidro solto, não. Com `climate` desligado, vale a temperatura base do bioma, e por isso só geia em biomas gelados.

### Estufa

Um cômodo fechado (`shelter.GlazedRoom`, com a mesma varredura dos abrigos) em que pelo menos metade do teto é da tag `terracore:greenhouse_glazing` sob o céu. Nela é sempre época e não geia. Funciona com o módulo `shelter` desligado. Cada varredura vale por 10 segundos e serve a todas as plantas do cômodo. A tag também entra em `minecraft:cannot_support_snow_layer`: a neve bloqueia a luz e, acumulada no teto, anularia a estufa no inverno.

### Solo

- A fertilidade vai de 0 a 100. A terra nova tem 50 e se comporta como no jogo original; só as que diferem disso ocupam espaço no chunk.
- Cada colheita madura consome o valor do data map `terracore:soil_demand`, também ao colher as plantas silvestres com a mão. A exceção é a frutinha doce do jogo: colhida sem quebrar o arbusto, ela não gasta o solo. Alternar culturas devolve 3 pontos à terra gasta, ou corta o consumo pela metade na terra rica.
- O pousio devolve 10 pontos por dia, até 50. É calculado sob demanda a partir do tempo de jogo, e por isso vale em chunks descarregados.
- O composto soma 25 pontos. É feito de comida estragada ou carne podre com terra, ou de sementes com farinha de osso.
- A fertilidade muda o crescimento (0,4 a 1,3) e a colheita (0,6 a 1,4). Usar uma enxada na plantação mostra a situação.

## Forja (implementado)

- **Rebolo de afiação:** cada clique é uma passada, que gasta 1 de durabilidade e dá um quarto do fio. O fio dura metade da vida da ferramenta (de 32 a 512 usos) e dá até 15% de dano e 20% de velocidade de mineração. O bônus é inteiro até metade do fio e depois diminui.
- **Forja:** sem tela. Um clique com `terracore:forge_fuel` a alimenta e cada clique com uma peça de `terracore:temperable` a aquece 250 °C.
- **Têmpera:** a partir de 750 °C, um clique em um caldeirão gasta um nível do líquido. A água dá 15% de durabilidade e 10% de desempenho; o óleo, 35% e 5%. É permanente, e temperar de novo troca uma pela outra. Abaixo de 750 °C a peça só esfria.
- **Queimaduras:** segurar metal a partir de 300 °C fere, salvo com um item de `terracore:hand_protection` na outra mão ou resistência ao fogo.

## Desastres (implementado)

Cada estação tem um evento, e só um acontece por vez. Ele vale para todas as dimensões com estações.

| Tipo | Estação | Duração padrão | Efeitos |
|---|---|---|---|
| `monsoon` | Primavera | 18000 | Tempestade, raios extras perto dos jogadores, vento leve, visibilidade reduzida |
| `heat_wave` | Verão | 48000 | +12 °C, céu limpo, mais sede, irrigação pela metade, terra exposta seca mais depressa, focos de incêndio |
| `gale` | Outono | 24000 | Vento de cerca de 65 km/h, que empurra o que está exposto, e neblina densa à noite |
| `blizzard` | Inverno | 18000 | -14 °C, neve no lugar da chuva, até 7 camadas acumuladas depressa, quase nenhuma visibilidade |

### Previsão e estado

- `terracore:disasters` (`DisasterData`, `SavedData`) guarda a fila, o evento em andamento e o tempo que fazia antes. É do mundo inteiro, e não um attachment de `Level`, porque o clima do jogo também é compartilhado.
- `ForecastQueue` mantém três eventos planejados, em instantes do relógio do Overworld. Todos entram na fila com pelo menos `forecastDays` de antecedência. Se a data, o relógio ou a config muda, o que deixou de valer é planejado de novo com a mesma antecedência.
- Um evento em andamento é contado em tempo de jogo. A intensidade sobe e desce em 600 ticks e é a mesma no cliente e no servidor sem novos pacotes. Uma noite dormida desconta da duração.
- O tempo do evento é reaplicado a cada segundo, porque dormir o limpa. No fim, volta o tempo anterior.
- `/terracore disaster trigger` funciona em qualquer estação e não mexe na fila; um evento natural que venceria durante outro é descartado. Com `season` desligado só há eventos por comando.

### Como os efeitos chegam aos outros módulos

`disaster` publica uma `WeatherAnomaly` (temperatura, secura, nevasca, vento) em `climate.ExtremeWeather`. Os outros módulos leem dali e não conhecem os desastres. Com `climate` desligado não há anomalia, e restam só o tempo imposto, os raios e a neve.

- **Vento** (`WindPush`): leva cada corpo na direção da velocidade do vento, sem nunca ultrapassá-la. É calculado onde o movimento da entidade é simulado: no cliente para o próprio jogador, no servidor para criaturas, nos dois para projéteis e itens. Um teto protege por completo; um muro a até 4 blocos contra o vento, 80%. A tag `terracore:wind_immune` isenta entidades.
- **Incêndio:** só de dia, a céu aberto, na tag `terracore:dry_vegetation`, fora de biomas úmidos e onde a regra de jogo deixa o fogo se espalhar.
- **Neve:** usa as regras de `SurfaceUpdater` no auge do inverno, em até 512 colunas por tick em volta dos jogadores.
- `blockDamageEnabled` desligado impede incêndios e neve extra e torna inofensivos os raios extras.

### Equipamentos

- **Estação meteorológica:** a céu aberto, emite de 1 a 14 enquanto o evento se aproxima e 15 durante ele. O comparador lê o tipo, de 1 a 4. Um clique mostra a previsão.
- **Barômetro:** mostra a pressão e a tendência, com metade da antecedência da estação e sem dizer o evento.
- **Condensador de raios:** para-raios com alcance de 192 blocos que tem preferência sobre os comuns. Guarda até 5 cargas, cada uma vale um sorteio de `terracore:harvest/lightning_condenser`. Só valem os que estão em chunks ativos.
- **Botas de neve e esquis:** +25% e +60% de velocidade na tag `terracore:snowy_ground`, sem afundar na neve fofa. Os esquis perdem 30% nos outros pisos.

### Cliente

`DisasterEffects` aproxima a neblina atmosférica do jogo pelos eventos `ViewportEvent.RenderFog` e `ComputeFogColor`. Ela só reduz distâncias, some em lugares fechados e não age na água, na lava nem com Cegueira. O mesmo arquivo cuida das partículas e do balanço da câmera. O uivo do vento é um dos [sons do ambiente](#ambiente-implementado).

## Engenharia térmica (implementado)

### Zonas aquecidas

`core.HeatZones` guarda, só no servidor e em memória, as áreas esféricas aquecidas de cada dimensão, indexadas por chunk. `engineering` as publica; os outros módulos consultam sem saber o que as produz.

- `warm` aproxima o ar do alvo conforme a força da zona. Nunca esfria nem passa do alvo, e zonas sobrepostas não se somam: vale a mais quente.
- A partir de 50% de força a zona impede gelo e neve, tanto os do mod (`SurfaceUpdater`) quanto os do jogo (`ServerLevelMixin`).
- Uma zona vence em 40 ticks se não for renovada. Assim o calor não sobrevive a um chunk descarregado.
- `warmingAreas` devolve as zonas com força para degelar que cobrem um ponto. O Guardião do Inverno a usa para saber se o aldeão e o sino estão na mesma.
- Leem as zonas: o rebanho, a temperatura do corpo (`VitalsTicker`), a geada (`Frost`), a roda d'água e a superfície. `Climate.airTemperature` continua sendo o ar de fora; `localTemperature` inclui as zonas.

### Rede de calor

- `HeatGraph` acha a rede com uma busca em largura por tubos, caldeiras e radiadores vizinhos por uma face. `HeatNetworks` guarda o resultado para todos os blocos da rede e o descarta quando um deles muda, quando um chunk tocado é carregado ou descarregado e a cada 10 segundos.
- A busca para em chunks não carregados. Uma rede acima de `maxNetworkSize` não conduz nada, para que o resultado não dependa de onde a busca começou.
- Uma vez por segundo, a primeira caldeira da rede resolve o fluxo por todas (`HeatMath.solve`). A perda dos tubos sai primeiro; o resto é dividido na mesma proporção entre os radiadores e cobrado das caldeiras conforme a pressão. Sem pedido de calor não há perda.

| Bloco | Regra |
|---|---|
| Caldeira | Queima `terracore:heating_fuel` e evapora água (8 baldes). Cheia de pressão ou sem água, o combustível espera; ela não explode. Sustenta cerca de dois radiadores de raio 8 a -30 °C |
| Tubo de calor | Perde 0,4 unidade por segundo cada um; a caldeira produz 200 |
| Radiador | Quatro raios, até `maxRadiatorRadius`. O gasto cresce com a área e com o frio. Mantém `radiatorTargetCelsius`, derrete neve e gelo contido, e um sinal de redstone o fecha |
| Fogueira reforçada | Aquece a até 10 blocos. Cada combustível dura oito vezes o que duraria na fornalha; sem ele, apaga |
| Forno de tijolo | Guarda o calor: leva um minuto para esquentar e dez horas do jogo para esfriar, contadas mesmo com o chunk descarregado. Assa o que o defumador do jogo assa enquanto estiver morno |
| Roda d'água | Um lado com correnteza dá sinal 5, até 15, e 50 mB de água por segundo ao tanque vizinho. Congela abaixo de 0 °C e volta a 2 °C, pela temperatura da água, que não muda com a hora do dia |

O mod não usa energia (FE): a roda entrega sinal de redstone e água.

## Ecologia (implementado)

### Pressão de caça

- `terracore:wildlife` (`WildlifeData`) guarda, por dimensão, a pressão de cada região de 8×8 chunks. Só as regiões caçadas ocupam espaço.
- Cada animal selvagem abatido por um jogador soma 1 ponto (dividido por `populationCapMultiplier`). Até 4 nada muda; de 4 a 16 os surgimentos naturais caem até zero. O jogador é avisado ao cruzar cada limite.
- **Só conta o que nasceu na natureza** (`Mob#getSpawnType` `NATURAL` ou `CHUNK_GENERATION`) e não tem dono. Crias, ovos e geradores ficam de fora: abater o próprio rebanho não esvazia a região.
- A recuperação só anda durante a primavera, e uma primavera inteira recupera qualquer região. É a diferença entre duas datas do calendário, então vale em chunks descarregados e com `/terracore season`. Voltar a data não muda nada. Em dimensões sem estações ela se distribui pelo ano.
- O corte acontece em `MobSpawnEvent.SpawnPlacementCheck`. Os animais que nascem com o terreno não são afetados.
- `/terracore wildlife` mostra a situação da região.

### Fauna

Os comportamentos são `Goal`s acrescentados quando a entidade entra no mundo. Leem a config e a estação a cada uso, então mudanças valem para quem já existe.

- **Abrigo:** em trovoada ou nevasca, os animais de `terracore:seeks_shelter` procuram um chão coberto a até 12 blocos e ficam nele. A busca é de `climate.Cover`, que os aldeões também usam: são sorteadas 48 colunas e testados no máximo 3 caminhos. Animais presos na guia não se movem. Só serve para animais que usam `Goal`; os que usam `Brain` ignoram a tag.
- **Matilha:** o inverno é rigoroso (`Climate.isHarshWinter`) com o ar a 0 °C ou menos, ou em uma nevasca. Os lobos selvagens seguem o mais antigo por perto e, em dois ou mais, caçam animais selvagens de `terracore:winter_prey`.
- **Território:** a matilha rosna e encara por 3,5 segundos quem chega a menos de 8 blocos, e só ataca quem fica. Desiste a 16 blocos. Um osso na mão a acalma. Um lobo sozinho nunca ataca. `predationMultiplier` muda a frequência da caça e da defesa.

### Pegadas

São partículas só do cliente (`client.Footprints`), nas tags `terracore:footprints/snow` e `terracore:footprints/mud`. Nada muda no mundo nem é salvo. Duram 30 segundos, somem se o bloco debaixo muda e não passam de 800. Seguem `footprintDurationMultiplier` e a opção de partículas do jogo.

### Flora sazonal

| Planta | Estação | Biomas (`terracore:grows/*`) | Uso |
|---|---|---|---|
| Erva medicinal | Primavera | Planícies, prados, florestas claras | Chá, bandagem, ensopado; seca não estraga |
| Framboesa silvestre | Verão | Florestas e taigas | Fruta, chá de frutas |
| Cantarelo dourado (raro) | Outono | Florestas escuras e antigas | Ensopado da floresta |

- `SeasonalPlantBlock` cresce e se espalha na sua estação ou em uma estufa; fora dela murcha até a raiz, que atravessa o inverno. A colheita com a mão deixa a planta viva.
- Cada muda nasce a até 2 blocos, nunca sobre terra arada, e para com 4 vizinhas.
- A geração usa um `neoforge:add_features` por planta, com biomas em tags. Chunks mais antigos que o mod não têm moitas; neles a flora chega pela brotação.
- **Brotação** (`WildRegrowth`): percorre em rodízio os chunks ativos, até `wildRegrowthChecksPerTick` por tick, e faz nascer uma muda em grama ou podzol na estação e no bioma da planta. A semente do mundo escolhe em quais chunks, na proporção da geração vezes `wildRegrowthMultiplier`, e um chunk que já tem a planta não ganha outra. Vale também para chunks novos, e nada é salvo.

## Rebanho (implementado)

- **Quem sente frio:** os animais de `terracore:livestock` (vaca, vaca-cogumelo, ovelha, porco, galinha e cabra), quando o inverno é rigoroso, o bioma tem precipitação e nenhum radiador aquece o lugar. Cada um é avaliado a cada `updateIntervalTicks`, defasado dos demais.
- **Regra** (`ColdStress`): ao relento, o animal se estressa. Um ambiente fechado de `shelter` evita o estresse, mas quem já passou frio só se recupera depois de comer. Sem o módulo de abrigo, basta um teto. Sem orçamento de varredura no tick, vale o estado anterior.
- **Efeitos:** não procria, não dá leite nem ensopado, não bota ovos, e a lã não volta a crescer. O estado vai para o cliente porque ordenhar troca o item na mão dos dois lados.
- **Cocho de feno:** guarda 18 porções no estado do bloco (`hay`), sem entidade de bloco. O trigo e o fardo vêm do data map `terracore:trough_feed`. O modelo mostra 4 níveis, e o comparador lê a quantidade.
- **Comer:** `FeedAtTroughGoal` acha o cocho por um ponto de interesse, a até 8 blocos. No frio, cada animal come uma porção por dia, dividido por `hayConsumptionMultiplier`. A ovelha tosquiada come em qualquer época, e a lã volta a crescer sem precisar de grama. Os animais de `Brain`, como a cabra, recebem o destino pela memória `WALK_TARGET`.

## Vilas (implementado)

- **Abrigo:** `terracore:take_shelter` é uma atividade do cérebro do aldeão. Entra no lugar da rotina em nevasca (onde há precipitação), em vendaval e, de dia, em onda de calor. Pânico, invasões e trocas valem mais. O aldeão vai para casa, para o local de trabalho ou para a cobertura mais próxima, nessa ordem, desde que haja caminho e teto. Na hora de dormir, quem tem cama vai para ela. No fim do perigo a rotina volta pelo horário do jogo.
- **Trocas da estação:** os conjuntos `terracore:farmer/winter` e `terracore:farmer/spring` são do datapack. Quando um jogador vai negociar, o fazendeiro ganha 3 trocas do conjunto da estação, depois das do jogo. A cópia em `seasonal_offers` permite tirar só elas quando a estação muda. No inverno ele compra carne e peixe salgados ou defumados por menos unidades que o açougueiro e o pescador, e menos ainda se tiverem os dois tratamentos. Também compra conservas, geleias, sidra e hidromel.
- **Guardião do Inverno:** no inverno, se um radiador aquece ao mesmo tempo o aldeão e um sino, o aldeão desconta `winterGuardianDiscount` do preço base, somado aos descontos do jogo. O efeito `terracore:winter_guardian` só avisa o jogador que está na área.

## Expedições (implementado)

- **Saco de dormir:** é um `AbstractBedBlock` de um bloco só, sempre com `PART = HEAD`, para caber no meio da tenda. Segue a regra da cama de palha para poder dormir, mas nunca define o renascimento nem explode. Agachar e usar o devolve ao inventário.
- **Trenó de carga:** estende o barco com baú do jogo, do qual aproveita inventário, direção, corda e flutuação. `getGroundFriction` devolve o atrito dos esquis (`SledMath`): gelo 0,975, neve 0,94 e o resto 0,75. O impulso vem do condutor, da ladeira e dos animais. Sobe degraus de um bloco e não afunda na neve fofa.
- **Quem move:** como no barco, o cliente do condutor ou, sem condutor, o servidor.
- **Animais:** os de `terracore:sled_pullers` (lobo, cavalo, burro e mula), domados e amarrados ao trenó pela guia do jogo. Um cavalo vale três lobos, e a força máxima é a de quatro. `PullSledGoal` os mantém à frente de um trenó conduzido; sem condutor, eles o arrastam pela corda.

## Ferimentos e resfriado (implementado)

| Mal | Causa | Efeito | Dura | Cura |
|---|---|---|---|---|
| Fratura | Queda que tire 6 de vida ou mais; chance de 20% a 80% | -20% de velocidade, -10% de pulo | 5 min | Tala |
| Sangramento | Corte corpo a corpo que tire 5 ou mais; chance de 25% a 60% | 1 de dano a cada 5 s | 30 s | Bandagem |
| Resfriado | 3 min com a roupa molhada e menos de 10 °C sentidos; chance de 60% | Mais lento, 2 °C a menos de resistência ao frio e ao calor | 10 min | Chá de ervas |

- **Nenhum mata e todos passam sozinhos.** O sangramento para com 2 de vida, e o pulo com fratura ainda alcança um bloco.
- O dano considerado é o que chegou à vida, então armadura, Queda Suave e absorção também evitam ferimentos.
- Cortam as armas de `terracore:cutting_weapons` e as criaturas de `terracore:cutting_attackers`. Projéteis e explosões não cortam.
- A tala e a bandagem não são gastas em quem não precisa. Os chás aquecem o corpo em 1 °C e zeram a exposição ao frio; o de ervas também cura o mal-estar. Só água fervida serve para fazê-los.
- Os multiplicadores são `injurySeverityMultiplier` (fratura e sangramento), `diseaseChanceMultiplier` (resfriado) e `recoveryRateMultiplier`, e cada mal tem o próprio interruptor.

## Ambiente (implementado)

Tudo aqui acontece só no cliente, sem pacotes novos nem mixins, e tem opção em `visual`.

### Sons

| Som (`terracore:ambient.*`) | Quando toca |
|---|---|
| `summer_cicadas` | Verão, de dia, com calor |
| `summer_crickets` | Verão, à noite |
| `spring_birds` | Primavera, de dia |
| `winter_ice` | Inverno, abaixo de 0 °C |
| `howling_wind` | Sempre que há vento, no volume da velocidade dele |

- `Ambience` mede o lugar a cada 10 ticks, `AmbienceMath` decide os volumes e `AmbientLoop` se aproxima deles aos poucos. A chuva e o vento calam os bichos. Os biomas vêm das tags `terracore:ambience/insects` e `terracore:ambience/birds`.
- **Abafamento** (`shelter.SoundMuffling`): em um cômodo fechado, segundo o último `VitalsPayload`, ouve-se 15% do som de fora, ou 40% se há uma abertura. Sem cômodo, contam a luz do céu e a profundidade: em uma caverna funda não se ouve nada. `shelterMuffling` escala o efeito.
- Os `.ogg` são sintetizados por `tools/generate_sounds.py`, sem gravações de terceiros, e se repetem sem emenda. Não os edite: mude o script e rode-o. `sounds.json` sai do `runData`.

### Efeitos visuais

- **Respiração** (`BreathVapor`): abaixo de 2 °C, jogadores e animais a até 16 blocos soltam vapor a cada 3 segundos. Dentro de casa, o próprio jogador usa a temperatura que o servidor informa. A tag `terracore:no_breath_vapor` isenta entidades.
- **Vaga-lumes** (`Fireflies`): nas noites secas de verão acima de 12 °C, nos biomas de `terracore:ambience/fireflies`, com a partícula do próprio jogo.
- **Bordas da tela** (`TemperatureVignette`): gelo com o corpo abaixo de 36 °C e um calor que pulsa acima de 38 °C. É uma camada do HUD, e nunca chega a cobrir a tela.

## Instrumentos (implementado)

Só mostram o que os outros módulos calculam. Não tapam a chuva nem o vento: ficam fora da tag que define o mapa de altura.

- **Catavento:** a seta aponta para o lado de onde o vento vem. `VaneMotion` é uma mola amortecida cujo balanço cresce com a velocidade. Roda só no cliente, porque o vento é o mesmo nos dois lados. Na calmaria a seta guarda a última direção, e debaixo de um teto fica parada.
- **Calendário de parede:** a propriedade `page` vai de 1 a 12, uma por fase, e é 0, em branco, onde não há estações. Um clique mostra a data, a próxima estação e a mesma previsão da estação meteorológica.
- **Termômetro de parede:** mede como o corpo sente o lugar, com paredes, fogo e zonas aquecidas, no intervalo de `climate.updateIntervalTicks`. A propriedade `reading` tem 16 marcas de 4 °C, de -20 °C a 40 °C, e é o próprio sinal do comparador. Uma folga evita que o sinal oscile. Usa o cache e o orçamento de varreduras de `shelter`.

## Interface (implementado)

### HUD

`StatusHud` decide o que mostrar, `HudPanel` desenha e `HudMath` faz as contas, sem depender da tela. O painel é uma pilha de linhas, cada uma com ícones de 16×16 e até duas linhas curtas de texto.

| Linha | Quando aparece |
|---|---|
| Estação, dia e ano | Com o módulo `season` ligado |
| Termômetro, com a temperatura do ar e a do corpo | Sobrevivência. O ícone segue o ar; a cor do texto do corpo, o estágio |
| Gota, que esvazia com a hidratação | Com a sede ligada. Pulsa a partir de 30% |
| Abrigo ventilado, vedado ou estufa; umidade; fumaça; ferimentos | Só o que vale no momento. Fumaça perigosa e ferimentos pulsam |
| Desastre | Pulsa enquanto se aproxima e fica fixo durante o evento |

- A posição vem de `anchor`, `offsetX`, `offsetY` e `scale`. O painel nunca sai da tela, não cobre os ícones de efeito do jogo, no canto superior direito, e nos cantos de baixo sobe quando alcançaria a barra de itens.
- Com o chat aberto, o painel de um canto de baixo some aos poucos. `chatBehavior` permite subi-lo para cima do chat, com o tamanho das opções do jogo, ou deixá-lo no lugar.
- `hydrationStyle` troca a gota do painel pelas dez gotas acima da fome (`HydrationBar`). `showNutrition` vem desligado.
- Os ferimentos são lidos dos efeitos do próprio jogador, sem pacote novo.

### Almanaque

- `AlmanacTopic` lista as 13 abas, uma por assunto, e as seções de cada uma, com um ícone. `AlmanacScreen` as divide entre os dois lados da página, para caberem na menor janela do jogo. O texto fica nos idiomas, em `terracore.almanac.<aba>.<seção>` e `.text`. Os números que a config muda não são citados, e as teclas entram como parâmetros, para o texto mostrar as que o jogador configurou.
- `AlmanacItem` abre `client.AlmanacScreen` por uma ação que o ponto de entrada do cliente define. Uma aba cujos módulos estão todos desligados ganha um aviso no topo da página.
- `season.giveAlmanacOnFirstJoin` entrega um exemplar a cada jogador na primeira entrada. Também pode ser fabricado com livro, carvão e sementes.
- `ModAdvancements` gera uma trilha de avanços com os mesmos assuntos, em `terracore:survival/*`.

### TerraLens (inspetor)

- `LensHud` descobre o alvo pela mira e monta o painel; `LensPanel` desenha e `LensMath` faz as contas. É uma camada registrada em `RegisterHudLayersEvent`, sem mixin de renderização, para conviver com Sodium e Iris. Abaixo das barras de chefe ele desce para não cobri-las.
- O cliente já sabe o nome, o mod, a ferramenta (`HarvestTool`, pelas tags do jogo), o andamento da quebra, o redstone (`RedstoneReading`), a vida e a armadura. O resto é pedido com `lens_request`: ao trocar de alvo, no máximo a cada 3 ticks, e a cada 10 enquanto o jogador olha para o mesmo lugar. O servidor não guarda quem olha para o quê.
- `LensModule` confere o alcance e a frequência antes de responder. `BlockInspector` e `EntityInspector` escrevem as linhas (`LensLine`), já com os textos traduzíveis e a barra opcional. Um módulo desligado, um recipiente trancado e uma criatura invisível não revelam nada.
- Para um bloco novo aparecer, acrescente a leitura em `BlockInspector`, usando a API pública do módulo dele.

### TerraRecipes (guia de receitas)

- **O cliente não conhece as receitas.** `GuideBuilder` monta o índice no servidor: as do jogo e de outros mods vêm de `Recipe#display()`, e as mecânicas do mod, das mesmas tags, data maps e constantes que o jogo usa (`FoodGuide`, `ForgeGuide`, `CropGuide`). Um módulo desligado não gera páginas, e uma receita quebrada de outro mod é pulada.
- `GuideSync` envia o índice em `OnDatapackSyncEvent`, ao entrar e a cada `/reload`. Ele é montado uma vez e guardado em bytes. `GuideCodec` escreve cada lista de alternativas, como "qualquer tábua", uma vez só, e `RecipeIndexPayload` divide o total em pedaços que `GuideReceiver` junta.
- As páginas já vêm com os itens no lugar das tags, porque o índice chega ao cliente antes delas.
- `GuidePanel` põe a lista de itens e os favoritos ao lado de qualquer inventário, só com os eventos `ScreenEvent`. `GuideScreen` é uma camada sobre o inventário, que continua aberto no servidor. As contas ficam em `GuideLayout` e `GuidePages`.
- `GuideSearch` ignora acentos e maiúsculas, no idioma do jogo, e entende `@mod` e `#tag`. Os favoritos ficam em `config/terracore-bookmarks.json`.
- **O botão `+` só pede.** `RecipeTransfer` confere a janela, a distância, a receita, o tamanho da grade e os ingredientes, e preenche pelo mesmo caminho do livro de receitas do jogo. Uma receita especial não se transfere.
- `CheatMode` entrega itens da lista a quem está no criativo ou é operador, só com `server.recipeGuideCheatMode`, que vem desligado. Cada entrega vai para o log.
- As duas ferramentas se desligam se um mod parecido estiver instalado (`OtherMods`), salvo se a config disser o contrário.

### Atlas (mapa e marcadores)

O mapa é do cliente: ele desenha só o que o jogador já viu, e o servidor não envia terreno. O pacote comum `atlas` tem o formato e as regras; o desenho fica em `client`.

- **Captura:** `MapCapture` guarda em `ScanQueue` os chunks carregados ou alterados e lê até `map.columnsPerTick` colunas por tick. Como o cliente não avisa que um bloco mudou, o sinal é `AddSectionGeometryEvent`. `MapSampler` lê cada coluna, e `BlockPalette` tira a cor média da textura em uso, inclusive a de outros mods e pacotes de recursos.
- **Estação:** a região guarda a cor natural e quanto a estação pesa em cada coluna. `MapShading` mistura o tom na hora de desenhar, com as cores de `SeasonalTint`, e assim uma área distante também muda com o ano. Neve e gelo são os blocos que estavam no mundo na última visita.
- **Cavernas:** `CaveDetector` percebe o teto e troca a superfície por uma fatia de 16 blocos (`MapLayers`). No Nether vale sempre a fatia. O chão aparece até 96 blocos abaixo dela, para que o mar de lava seja visto do alto.
- **Disco:** `MapRegion` cobre 256×256 colunas e `MapRegionCodec` a grava comprimida, com versão, em `terracore/atlas/<mundo>/<dimensão>/<camada>/<x>.<z>.tcmap`, na pasta do jogo. Um arquivo corrompido é ignorado, e o lugar volta a ser explorado. A leitura e a gravação não ocorrem na thread do jogo.
- **Que mundo é este:** `Landmarks` (`SavedData` `terracore:landmarks`) sorteia um UUID por mundo, enviado em `atlas_sync`. O endereço do servidor não serviria: o mesmo endereço pode trocar de mundo.
- **Desenho:** `MapTextures` mantém uma textura por região, e `MapQuads` as entrega à interface como geometria comum. `WaypointMarkers` projeta os marcadores do mundo na tela com a matriz da câmera (`ScreenProjection`). Não há mixin de renderização, para conviver com Sodium e Iris.
- **Lugar na tela:** `HudLayout` conhece os retângulos do minimapa e do painel. No mesmo canto, o painel vai para baixo do minimapa; o TerraLens desvia dos dois; e os ícones de efeito do jogo empurram o minimapa.
- **Marcadores:** `WaypointStore` os guarda em `waypoints.json`, ao lado do mapa. A tenda e o trenó vêm de `Landmarks`, em que `TentItem`, `TentBlock` e `CargoSled` anotam onde estão; a morte vem do próprio jogador. Um marcador automático que o jogador apagou não volta para o mesmo lugar.
- **Compartilhar:** `WaypointShare` escreve o marcador em um texto curto. O servidor o confere e envia a mensagem, traduzida no idioma de quem lê; o clique roda `/terracore_waypoint`, um comando que só existe no cliente.
- **Teleporte:** `MapTeleport` confere permissão, limites do mundo e frequência no servidor, e procura um lugar seguro na coluna.
- **Modo imersivo:** com `atlas.requireCompass`, no servidor, ou `map.requireCompass`, no cliente, o mapa e os marcadores só aparecem para quem leva a bússola.

### Texturas

Todas são desenhadas por `tools/generate_assets.py`, com uma paleta única. Não edite os PNG: mude o script e rode-o. O resultado é sempre o mesmo, e `--check` acusa arquivos desatualizados ou sem gerador.

## Rede

| Payload | Direção | Quando |
|---|---|---|
| `terracore:season_sync` (**implementado**) | servidor → cliente | Login e mudança de dia, fase ou config da estação |
| `terracore:vitals` (**implementado**) | servidor → cliente | Mudança visível de temperatura, abrigo, estufa, fumaça, sede ou nutrição do próprio jogador |
| `terracore:spoilage_clock` (**implementado**) | servidor → cliente | Login e a cada 10 segundos, para as dicas de validade |
| `terracore:drink_water` (**implementado**) | cliente → servidor | Agachado e de mão vazia, clique na água |
| `terracore:disaster_sync` (**implementado**) | servidor → cliente | Login e quando um evento é anunciado, começa, encurta ou termina |
| `terracore:lens_request` (**implementado**) | cliente → servidor | Enquanto o jogador olha para um bloco ou uma criatura |
| `terracore:lens_data` (**implementado**) | servidor → cliente | Resposta a cada `lens_request`, com o alvo |
| `terracore:recipe_index` (**implementado**) | servidor → cliente | Login e `/reload`, em um ou mais pedaços |
| `terracore:transfer_recipe` (**implementado**) | cliente → servidor | Botão `+` da tela de receitas |
| `terracore:cheat_item` (**implementado**) | cliente → servidor | Clique na lista com o modo de pegar itens ligado |
| `terracore:atlas_sync` (**implementado**) | servidor → cliente | Login e quando a tenda ou o trenó do jogador muda de lugar |
| `terracore:share_waypoint` (**implementado**) | cliente → servidor | Botão de compartilhar um marcador |
| `terracore:map_teleport` (**implementado**) | cliente → servidor | Botão de teleporte do mapa |

- Cada módulo registra os próprios payloads em `RegisterPayloadHandlersEvent`, com a versão de `core.TerraCoreNetwork`. Mude a versão a cada quebra de formato.
- Os handlers do cliente ficam em `client` e são registrados por `RegisterClientPayloadHandlersEvent`.
- O servidor valida todo pacote recebido: distância, item na mão, taxa de envio e módulo ativado.

## Blocos, itens e entidades

Cada módulo tem os próprios `DeferredRegister`, no namespace `terracore`, e os liga ao barramento no seu método `register`, chamado pelo construtor de `TerraCore`. Assim `core` não depende dos módulos.

| Módulo | Implementado | Planejado |
|---|---|---|
| `core` | Núcleo criogênico | — |
| `season` | — | Calendário de mão |
| `food` | Barril de salga, defumador aprimorado, caixa de gelo, barril térmico, sal, comida estragada; panela de ferro, barril de fermentação, pote de conserva, pratos quentes, bebidas geladas e conservas | Varal de secagem |
| `shelter` | Tenda portátil | — |
| `expedition` | Saco de dormir, trenó de carga (entidade) | — |
| `thermal` | Forros de lã (frio) e de cana (calor), por receita; roupas de pele e de linho, traje climatizado | — |
| `engineering` | Fogueira reforçada, forno de tijolo, roda d'água, caldeira a vapor, tubo de calor, radiador | — |
| `health` | Cantil de couro, filtro de carvão, tala, bandagem, chá de ervas, chá de frutas | — |
| `ecology` | Erva medicinal, framboesa silvestre, cantarelo dourado, ervas secas, ensopado da floresta | — |
| `agriculture` | Composto orgânico | Aspersor |
| `forge` | Forja, rebolo de afiação, caldeirão com óleo, óleo de têmpera | Tenaz |
| `almanac` | Almanaque do Sobrevivente | — |
| `atlas` | Bússola do Cartógrafo | — |
| `livestock` | Cocho de feno | — |
| `instrument` | Catavento, calendário de parede, termômetro de parede | — |
| `disaster` | Estação meteorológica, barômetro, condensador de raios, botas de neve, esquis | Tornado (entidade) |

- **Registros nunca dependem da config.** Ids diferentes entre cliente e servidor impedem a conexão. Um módulo desativado mantém os blocos e itens e só desliga o comportamento.
- Valores por bloco ou item ficam em data maps, para que datapacks deem suporte a outros mods sem código. A estação de cultivo usa tags pelo mesmo motivo.
- Receitas, avanços, loot, tags, data maps, tipos de dano, trocas de aldeões, geração de mundo e modelos são gerados por `runData` em `src/generated/resources`. Mude o código em `datagen`, nunca os JSON.

| Data map | Chave | Valor |
|---|---|---|
| `terracore:thermal_block` | bloco | Graus somados ao ambiente, fumaça emitida (1 é uma fogueira) e alcance ao ar livre (5 por padrão, até 12) |
| `terracore:clothing_insulation` | item | Graus de proteção contra o frio e o calor; substitui o das tags `terracore:clothing/*`. O mod não define nenhum |
| `terracore:suit_fuel` | item | Carga que o item dá ao traje climatizado |
| `terracore:block_insulation` | bloco | Isolamento de 0 a 1; sem valor, 0,35 |
| `terracore:shelf_life` | item | Validade em dias; sem valor, não estraga, salvo as conservas |
| `terracore:meal_effects` | item | Efeito, nível e segundos que a comida ou bebida deixa |
| `terracore:coolant` | item | Duração do gelo na caixa, em relação a um bloco de gelo |
| `terracore:trough_feed` | item | Porções que o item põe no cocho de feno |
| `terracore:hydration` | item | Pontos de hidratação ao consumir |
| `terracore:soil_demand` | bloco | Fertilidade que cada colheita consome; sem valor, 5 |

**Datapacks e outros mods:** o [DATAPACKS.md](DATAPACKS.md) é a referência pública, em inglês, de todos os data maps e tags. O `DatapackGuideTest` lê cada exemplo dele com os leitores do jogo e falha se um data map ou uma tag ficar de fora. Os arquivos em `src/gametest/resources/data/terracore` são o suporte de um mod fictício, conferido por `DatapackGameTests`.

## Configuração (implementado)

| Classe | Tipo no FML | Arquivo | Seções |
|---|---|---|---|
| `ServerConfig` | `SYNCED` | `terracore-synced.toml` | `server`, `season`, `climate`, `shelter`, `food`, `agriculture`, `forge`, `disaster`, `thermal`, `engineering`, `ecology`, `health`, `livestock`, `village`, `expedition`, `atlas` |
| `ClientConfig` | `CLIENT` | `terracore-client.toml` | `hud`, `visual`, `lens`, `recipes`, `map`, `minimap`, `waypoints` |

- `SYNCED` é o tipo que substituiu `SERVER`: o servidor decide e o NeoForge envia os valores aos clientes.
- Cada seção é uma classe em `config.section` que herda o toggle `enabled` de `ConfigSection`. Uso: `ServerConfig.INSTANCE.food.spoilageRateMultiplier.getAsDouble()`. A exceção é `server` (`GeneralConfig`), que não é um módulo.
- O padrão dos multiplicadores é `1.0`, o comportamento planejado do módulo. A exceção é `agriculture.outOfSeasonGrowthMultiplier`, um fator de 0 a 1.
- Todas as opções têm efeito. Uma opção nova entra junto com a mecânica que ela controla.
- A tela de config do NeoForge está registrada em `TerraCoreClient`.

Para criar uma opção: declare o campo na seção, acrescente nome e `.tooltip` nos dois idiomas e rode os testes.

## Desempenho

- Nenhum módulo percorre todos os chunks ou entidades a cada tick. O trabalho periódico usa os intervalos da config e é distribuído entre os ticks.
- `shelter` limita as varreduras por tick (`maxScansPerTick`) e o volume (`maxRoomVolume`), e reaproveita o último resultado.
- O mod nunca carrega chunks, com uma exceção: o teleporte pelo mapa, um pedido explícito que age como o `/tp`. Quando o efeito depende do tempo decorrido, o chunk é compensado ao ser carregado.

## Testes

| Tipo | Local | Cobre |
|---|---|---|
| JUnit | `src/test` | Fórmulas, codecs e config |
| `I18nIntegrityTest` | `src/test` | Os dois idiomas têm as mesmas chaves, todas usadas e traduzidas; registros, telas de config, teclas, sons, avanços, mortes e almanaque têm nome; e o código não tem texto fixo |
| `AssetIntegrityTest` | `src/test` | Tudo o que está registrado tem modelo, textura desenhada, receita, loot e nome. As listas saem dos registros, e os JSON são lidos com os codecs do jogo. Também acusa arquivos sem uso e tags ou data maps que não carregam |
| `DatapackGuideTest` | `src/test` | Os exemplos do DATAPACKS.md carregam, e ele cita todas as tags e data maps |
| `SoundIntegrityTest` | `src/test` | Cada som tem definição, legenda nos dois idiomas e um `.ogg` que o jogo decodifica e repete sem estalo |
| JUnit com servidor | `src/test`, com `EphemeralTestServerProvider` | Carregamento de config, datapacks e registros |
| GameTest | `src/gametest`, mod `terracore_gametest` | Comportamento no mundo: blocos, entidades, ticks |

Fórmulas ficam em métodos puros, sem `Level` nem config nos parâmetros, para serem testadas no JUnit.
