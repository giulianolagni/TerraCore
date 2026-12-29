package com.terracore.guide;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terracore.guide.GuideSearch.Entry;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GuideSearchTest {
    private static final Entry SLED = Entry.of("Trenó de Carga", "terracore", "TerraCore", List.of("minecraft:boats"));
    private static final Entry PLANKS = Entry.of("Tábuas de Carvalho", "minecraft", "Minecraft", List.of("minecraft:planks", "c:planks"));
    private static final Entry FOREIGN = Entry.of("Iron Gear", "othermod", "Outro Mod Ácido", List.of("c:gears/iron"));

    private static boolean finds(String query, Entry entry) {
        return new GuideSearch(query).matches(entry);
    }

    @ParameterizedTest
    @ValueSource(strings = {"treno", "TRENÓ", "Trenó", "carga treno", "  trenó   de ", "tre", ""})
    void accentsCaseAndOrderDoNotMatter(String query) {
        assertTrue(finds(query, SLED));
    }

    /** O acento também pode chegar como um caractere separado, de alguns teclados. */
    @Test
    void decomposedAccentsAreTheSame() {
        assertTrue(finds("treno\u0301", SLED));
        assertTrue(finds("tábua", PLANKS));
        assertTrue(finds("tabua carvalho", PLANKS));
    }

    @Test
    void everyWordMustMatch() {
        assertFalse(finds("treno carvalho", SLED));
        assertFalse(finds("treno", PLANKS));
    }

    @Test
    void modPrefixSearchesTheIdAndTheName() {
        assertTrue(finds("@terra", SLED));
        assertFalse(finds("@terra", PLANKS));
        assertTrue(finds("@othermod", FOREIGN));
        assertTrue(finds("@outromodacido", FOREIGN));
        assertTrue(finds("@minecraft tabuas", PLANKS));
        assertFalse(finds("@minecraft treno", SLED));
    }

    @Test
    void tagPrefixSearchesTheTags() {
        assertTrue(finds("#planks", PLANKS));
        assertTrue(finds("#c:planks", PLANKS));
        assertTrue(finds("#gears/iron @other", FOREIGN));
        assertFalse(finds("#planks", SLED));
        assertFalse(finds("planks", PLANKS), "sem o prefixo, só o nome conta");
    }

    @ParameterizedTest
    @ValueSource(strings = {"@", "#", "@ #"})
    void unfinishedPrefixFiltersNothing(String query) {
        assertTrue(finds(query, SLED) && finds(query, PLANKS));
    }
}
