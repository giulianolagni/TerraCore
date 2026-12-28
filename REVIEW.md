# Review guide

- Severe here means: a world or player save that no longer loads, a dedicated server crash, client and server out of sync, a client able to bypass server checks, or work that scales with all loaded chunks or entities on every tick.
- Treat a renamed or removed registry ID, `SavedData` ID, attachment ID, component ID or codec field as severe: existing worlds lose that data silently, and tests on fresh worlds stay green.
- Cite file and line for every finding, with the input or world state that triggers it. If you cannot show that, leave it out.
- When a bug follows a pattern, search for the same pattern elsewhere and report it once with all locations.
- Check that common code does not reference `net.minecraft.client`, that behavior checks its module's `isEnabled()`, and that a payload format change bumps `TerraCoreNetwork.PROTOCOL_VERSION`.
- Check that a GameTest can fail: the test world is a desert with a closed sky, so climate tests that do not set the biome prove nothing.
- Skip `src/generated/`, the Gradle wrapper, generated textures, and anything `scripts/check.sh` already verifies.
- Style and naming are a Nit. Report five of those at most.
