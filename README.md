# TerraViva

Mod de realismo e estações do ano para **Minecraft Java Edition 26.4.1**, feito para **NeoForge**.

O ano tem quatro estações que mudam o clima, a duração do dia, as plantações e a fauna. O jogador precisa cuidar da temperatura do corpo, da sede e dos ferimentos, conservar comida, construir abrigos que retêm calor e se preparar para monções, ondas de calor, vendavais e nevascas.

Versão atual: **1.0.0**. Idiomas: português (Brasil) e inglês.

## Requisitos

| Item | Versão |
|---|---|
| Minecraft Java Edition | 26.4.1 |
| NeoForge | 26.4.1.7-beta ou superior, para a 26.4.1 |
| Java | 25 |

O mod não depende de nenhum outro. Ele precisa estar no **servidor e em todos os clientes**, na mesma versão.

## Instalação

### Cliente

1. Instale o NeoForge para a 26.4.1 com o instalador de [neoforged.net](https://neoforged.net/).
2. Copie `terraviva-neoforge-26.4.1-1.0.0.jar` para a pasta `mods` do jogo (no Windows, `%APPDATA%\.minecraft\mods`).
3. Abra o jogo com o perfil do NeoForge.

### Servidor dedicado

1. Com o Java 25, instale o servidor: `java -jar neoforge-26.4.1.7-beta-installer.jar --installServer`.
2. Copie o jar do TerraViva para a pasta `mods` do servidor.
3. Leia a [EULA do Minecraft](https://aka.ms/MinecraftEULA) e, se concordar, defina `eula=true` em `eula.txt`.
4. Inicie com `run.bat` ou `run.sh`.
5. Na 26.4.1, a whitelist já vem ligada: libere cada jogador com `whitelist add <nome>` no console ou use `white-list=false` em `server.properties`.

Em mundos que já existem, as plantas silvestres só nascem em chunks novos.

## Módulos

Cada módulo pode ser desligado na config. Os blocos e itens continuam existindo; só o comportamento para.

| Módulo | O que faz |
|---|---|
| `season` | Quatro estações com três fases cada, duração do dia variável, neve, gelo, lama e poças, cores de folhas e grama |
| `climate` | Temperatura do ar em °C, conforme bioma, altitude, estação, horário e chuva; vento |
| `shelter` | Reconhece cômodos fechados, isolamento, fontes de calor e fumaça; tenda portátil |
| `thermal` | Temperatura do corpo, roupas molhadas, roupas de pele e de linho, traje climatizado |
| `food` | Comida que estraga, porões, salga, defumação, caixa de gelo, barril térmico e bônus por dieta variada |
| `agriculture` | Culturas por estação, geada, estufas, fertilidade, rotação de culturas e composto |
| `forge` | Afiação no rebolo, aquecimento na forja e têmpera em água ou óleo |
| `disaster` | Monção, onda de calor, vendaval e nevasca, com previsão e equipamentos |
| `engineering` | Fogueira reforçada, forno de tijolo, roda d'água, caldeira a vapor, tubos de calor e radiadores |
| `ecology` | Pressão de caça, animais que buscam abrigo, matilhas de lobos e plantas silvestres |
| `health` | Sede, água segura, fraturas, sangramento e resfriado |

O HUD mostra estação, temperatura, sede, abrigo, ferimentos e avisos de desastre.

## Como progredir

Cada jogador recebe o **Almanaque do Sobrevivente** na primeira entrada. Ele explica todos os sistemas e também pode ser fabricado com um livro, carvão e sementes. Os avanços do mod seguem esta árvore:

```text
Notas de Sobrevivência (Almanaque)
├─ Água Cristalina (filtro de carvão)
│  └─ Primeiros Socorros (bandagem, tala ou chá quente de ervas)
├─ Fora da Trilha (uma planta silvestre)
│  ├─ Um Ano na Mata (as três plantas silvestres)
│  └─ Prato Colorido (efeito de bem nutrido)
├─ Casa nas Costas (tenda portátil)
│  └─ Vestido para o Inverno (as quatro roupas de pele)
├─ Ferro em Brasa (forja)
│  ├─ Resfriamento Lento (óleo de têmpera)
│  └─ A Todo Vapor (caldeira a vapor)
│     └─ Qualquer Tempo (traje climatizado completo)
└─ Sob Pressão (barômetro)
   └─ A Previsão de Amanhã (estação meteorológica)
      └─ Tempestade Engarrafada (condensador de raios)
```

Um caminho sugerido para o primeiro ano:

1. **Primavera:** faça um cantil e ferva a água. Plante o que é da estação e colha ervas medicinais.
2. **Verão:** use roupas de linho e evite o sol forte. Colha framboesas e conserve comida em um porão ou no barril de salga.
3. **Outono:** estoque comida e combustível, forre as roupas com lã e isole a casa. Fogo em lugar fechado precisa de chaminé.
4. **Inverno:** vista as peles e cultive em uma estufa. Com ferro e cobre, aqueça a base com caldeira, tubos e radiadores.

As receitas aparecem no livro de receitas do jogo.

## Comandos

Todos exigem permissão de mestre do jogo (nível 2 de operador) e também funcionam no console do servidor, sem a barra.

| Comando | O que faz |
|---|---|
| `/terraviva season get` | Mostra a estação, a data e a duração do dia |
| `/terraviva season set <spring\|summer\|autumn\|winter> <early\|mid\|late>` | Muda a estação e a fase |
| `/terraviva day set <dia>` | Muda o dia do ano |
| `/terraviva forecast` | Mostra os próximos desastres planejados |
| `/terraviva disaster list` | Lista os desastres, com estação, duração e situação |
| `/terraviva disaster trigger <monsoon\|heat_wave\|gale\|blizzard>` | Inicia um desastre, em qualquer estação |
| `/terraviva disaster stop` | Encerra o desastre em andamento |
| `/terraviva wildlife` | Mostra a pressão de caça na região |

## Configuração

Os arquivos ficam na pasta `config` e são criados na primeira execução. Cada opção tem uma descrição no próprio arquivo e na tela de config do jogo (Mods → TerraViva → Config).

| Arquivo | Conteúdo |
|---|---|
| `terraviva-synced.toml` | Regras do jogo. Em um servidor, valem as dele, enviadas aos clientes |
| `terraviva-client.toml` | HUD e efeitos visuais de cada jogador |

Algumas opções úteis:

| Opção | Padrão | Efeito |
|---|---|---|
| `<módulo>.enabled` | `true` | Liga ou desliga o módulo |
| `season.daysPerSeason` | `24` | Dias do Minecraft em cada estação |
| `season.startingSeason` | `SPRING` | Estação em que um mundo novo começa |
| `season.giveAlmanacOnFirstJoin` | `true` | Entrega o almanaque na primeira entrada |
| `food.spoilageRateMultiplier` | `1.0` | Velocidade com que a comida estraga; 0 desliga |
| `health.thirstRateMultiplier` | `1.0` | Velocidade da sede; 0 desliga |
| `agriculture.outOfSeasonGrowthMultiplier` | `0.25` | Crescimento fora de época; 0 impede |
| `disaster.frequencyMultiplier` | `1.0` | Frequência dos desastres; 0 deixa só os iniciados por comando |
| `disaster.blockDamageEnabled` | `true` | Permite que desastres causem incêndios e neve extra |
| `hud.anchor` | `TOP_LEFT` | Canto da tela em que o HUD aparece |

`climate.humidityMultiplier` e `climate.precipitationFrequencyMultiplier` existem no arquivo, mas ainda não têm efeito.

Datapacks podem ajustar culturas, validade dos alimentos, isolamento, fontes de calor e outros valores por tags e data maps. As listas estão no [ARCHITECTURE.md](ARCHITECTURE.md).

## Compilar

É preciso ter um JDK 25. O Gradle vem com o projeto.

```powershell
$env:JAVA_HOME = 'C:\caminho\do\jdk-25'; .\gradlew.bat build
```

```bash
JAVA_HOME=/caminho/do/jdk-25 ./gradlew build
```

O resultado fica em `build/libs/terraviva-neoforge-26.4.1-1.0.0.jar`.

| Tarefa | O que faz |
|---|---|
| `build` | Compila, roda o JUnit e gera o jar |
| `test --rerun` | Roda o JUnit sem usar o cache |
| `runGameTestServer` | Roda os testes dentro do jogo |
| `runClient` | Abre o jogo com o mod, na pasta `run` |
| `runServer` | Abre um servidor dedicado, na pasta `run/server`; aceite a EULA nela antes |
| `runData` | Gera de novo receitas, tags, modelos e avanços |

O console do `runServer` não recebe comandos digitados. Para usá-los, entre como operador ou ative o RCON em `run/server/server.properties`.

O [ARCHITECTURE.md](ARCHITECTURE.md) descreve o desenho dos sistemas, e o [CLAUDE.md](CLAUDE.md), as regras de desenvolvimento e as diferenças da API da 26.4.1.

## Licença

Todos os direitos reservados.
