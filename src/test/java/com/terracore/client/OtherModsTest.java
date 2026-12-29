package com.terracore.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class OtherModsTest {
    @ParameterizedTest
    @ValueSource(strings = {"jade", "wthit", "theoneprobe"})
    void inspectorYieldsToSimilarMods(String mod) {
        assertTrue(OtherMods.replaces(OtherMods.INSPECTORS, true, Set.of("terracore", mod)::contains));
        assertFalse(OtherMods.replaces(OtherMods.INSPECTORS, false, Set.of("terracore", mod)::contains), "o jogador quis manter os dois");
        assertFalse(OtherMods.replaces(OtherMods.RECIPE_VIEWERS, true, Set.of("terracore", mod)::contains), "não mexe no guia");
    }

    @ParameterizedTest
    @ValueSource(strings = {"jei", "emi", "roughlyenoughitems"})
    void guideYieldsToSimilarMods(String mod) {
        assertTrue(OtherMods.replaces(OtherMods.RECIPE_VIEWERS, true, Set.of("terracore", mod)::contains));
        assertFalse(OtherMods.replaces(OtherMods.RECIPE_VIEWERS, false, Set.of("terracore", mod)::contains));
        assertFalse(OtherMods.replaces(OtherMods.INSPECTORS, true, Set.of("terracore", mod)::contains));
    }

    @Test
    void nothingChangesWithoutThem() {
        for (List<String> mods : List.of(OtherMods.INSPECTORS, OtherMods.RECIPE_VIEWERS)) {
            assertFalse(OtherMods.replaces(mods, true, Set.of("minecraft", "neoforge", "terracore")::contains));
        }
    }
}
