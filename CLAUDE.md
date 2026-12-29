# TerraCore

A realism and seasons mod for Minecraft 26.4.1 on NeoForge 26.4.1.7-beta, written in Java 25. `ARCHITECTURE.md` (in Portuguese) says where each piece of data lives and how modules talk; read the matching section before changing a system.

## Commands

```sh
bash scripts/check.sh                        # fast gate: compile everything and run the unit tests
./gradlew build runGameTestServer --continue # full verification, including the in-game tests
./gradlew test --tests '*SeasonDateTest'     # a single unit test class
./gradlew runData                            # regenerate src/generated/resources after changing datagen
./gradlew runClient                          # start the game; runServer starts a dedicated server
```

On Windows, use `.\gradlew.bat` in PowerShell and run the scripts from Git Bash. `build` does not run the GameTests. Pass several tasks to one Gradle invocation instead of starting two: they run in parallel, while two processes compete for the same locks.

### JDK 25

The Gradle toolchain in `build.gradle` compiles, tests and runs the game on JDK 25, whatever `JAVA_HOME` is. Gradle finds an installed Temurin 25 or downloads one. `JAVA_HOME` only has to point to JDK 17 or later, to start Gradle itself.

Do not change the user or system `JAVA_HOME` (no `setx`): other projects on the same machine may need an older JDK. If a command must start on JDK 25, set it for that command only:

```sh
JAVA_HOME=/path/to/jdk-25 ./gradlew build
```

```powershell
$old = $env:JAVA_HOME; $env:JAVA_HOME = '<path to JDK 25>'; .\gradlew.bat build; $env:JAVA_HOME = $old
```

Keep machine-specific paths out of tracked files, including `gradle.properties`.

## NeoForge 26.4.1

- **Check the real signature before using a Minecraft, NeoForge or FML class.** 26.4 renamed and reshaped much of the 1.21 API, and the official docs and primers lag behind. `docs/neoforge-26.4.md` says where the sources are and lists the differences found so far; add to it when you find another.
- Config types are `LOCAL`, `CLIENT`, `SYNCED` and `STARTUP`. `SYNCED` replaced `SERVER`, and its values throw if read before the server starts.
- Brigadier's own numeric and string arguments crash the server when the command tree is built. Use `IntegerArgument`, `FloatArgument` and `StringArgument` from `net.minecraft.commands.arguments`.
- Versions are pinned in `gradle.properties`. The testframework version must match NeoForge.

## Constraints

- **Registry, `SavedData`, attachment and component IDs are permanent once released.** They are stored in worlds, so renaming one drops the player's data.
- **Common code never references `net.minecraft.client`.** The dedicated server does not have those classes and crashes when it loads one.
- **Behavior checks `ServerConfig.INSTANCE.<module>.isEnabled()`; registration never depends on config.** Client and server registries must match, and a disabled module must not delete blocks from a world.
- **No module walks all chunks or entities per tick, and the mod never loads chunks.** Periodic work follows config intervals; elapsed time is compensated when a chunk loads.
- **Modules depend on each other only in the direction shown in `ARCHITECTURE.md`**, through small static APIs, so each one still works with the others disabled.
- **Bump `TerraCoreNetwork.PROTOCOL_VERSION` when a payload format changes**, so mismatched versions refuse to connect instead of misreading packets.
- **Mixins live in `com.terracore.mixin` and only where NeoForge has no event**, because they break most easily on updates.
- **Do not edit PNG files or `src/generated/resources` by hand.** They are overwritten by `tools/generate_assets.py` (needs the packages in `tools/requirements.txt`; `--check` compares without writing) and by `runData`. The same goes for the `.ogg` files, synthesized by `tools/generate_sounds.py`: never add recorded audio.
- **The mod is fully bilingual: every text a player can read exists in `en_us.json` and `pt_br.json`, added in the same change.** This covers items, blocks, effects, HUD, screens, tooltips, commands, status messages, deaths and advancements.
  - Use `Component.translatable(...)`. `Component.literal(...)` is only for separators, numbers and symbols, never for words or a variable holding text.
  - Both files have the same keys and placeholders, in UTF-8 without BOM and with LF. The Portuguese is natural Brazilian Portuguese with accents, never a copy of the English. `I18nIntegrityTest` checks all of this, and that no key is left unused; a text that is the same in both languages on purpose goes in its `SAME_IN_BOTH`.
- **Every config option needs a name and a `.tooltip` in both languages.** The English tooltip repeats the TOML comment; a unit test compares them. An option ships together with the behavior it controls.
- **Tags and data maps are a public API for datapacks and other mods.** Document each new one in `DATAPACKS.md`; `DatapackGuideTest` checks this and loads its examples.
- Packages are `@NullMarked`. Identifiers are in English; existing code comments and `ARCHITECTURE.md` are in Portuguese.
- No TODOs, stubs or placeholders in code. Plans go in `ARCHITECTURE.md`, so what is in the code works.

## Tests

- Pure logic, codecs, config and assets go in JUnit (`src/test`). `AssetIntegrityTest` fails when something registered lacks a model, texture, recipe, loot table or name.
- Anything that needs blocks, entities or ticks is a GameTest (`src/gametest`), a separate mod that never enters the jar. Copy the style of `ConfigGameTests`, and read the GameTest section of `docs/neoforge-26.4.md` first: the test world has traps that make a test pass without proving anything.
- Confirm `All N required tests passed` in the `runGameTestServer` output, with N higher after adding a test.

## When a task is done

- `scripts/check.sh` passes, and so does `runGameTestServer` if in-game behavior changed.
- Generated resources are up to date and committed.
- The change is merged and local `main` is synced, as described below.

## Git & Commits

- Write commit messages, PR titles and descriptions, and new documentation in English. `ARCHITECTURE.md` stays in Portuguese.
- Use Conventional Commits: `feat:`, `fix:`, `chore:`, `ci:`, `docs:`, `refactor:`, `test:`.
- This applies going forward. Never rewrite existing history to translate old commits.
- Never add `Co-Authored-By` trailers or AI tool footers.

## Autonomous Delivery

- Complete tasks end to end on a feature branch: run the local checks, commit, push, open a PR (`gh pr create`), wait for CI (`gh pr checks --watch`), merge once it is green (`gh pr merge --merge --delete-branch`), then sync (`git switch main && git pull origin main`).
- Never push directly to `main`; changes reach it only through a PR.
- Do not hand the user a list of `!` shell commands for routine git, PR, merge or release steps that `.claude/settings.json` allows. Stop and ask only when CI still fails after fix attempts, a destructive operation is genuinely needed, or a safety rule blocks the action.
