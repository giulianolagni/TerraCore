package com.terracore.guide;

import java.text.Normalizer;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Busca de itens por nome, {@code @mod} e {@code #tag}. Ignora maiúsculas e acentos: "treno" acha "Trenó". Os termos são
 * separados por espaços, e o item precisa atender a todos.
 */
public final class GuideSearch {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

    private final List<String> words;
    private final List<String> mods;
    private final List<String> tags;

    /**
     * Um item pronto para a busca, com os textos já normalizados.
     *
     * @param mods id e nome do mod, sem espaços
     */
    public record Entry(String name, Set<String> mods, Set<String> tags) {
        public static Entry of(String name, String modId, String modName, Collection<String> tags) {
            return new Entry(normalize(name), Stream.of(modId, modName).map(GuideSearch::compact).collect(Collectors.toUnmodifiableSet()),
                    tags.stream().map(GuideSearch::normalize).collect(Collectors.toUnmodifiableSet()));
        }
    }

    public GuideSearch(String query) {
        List<String> terms = List.of(normalize(query).strip().split("\\s+"));
        this.words = terms.stream().filter(term -> !term.isEmpty() && !isPrefixed(term)).toList();
        this.mods = withPrefix(terms, "@").stream().map(GuideSearch::compact).toList();
        this.tags = withPrefix(terms, "#");
    }

    private static boolean isPrefixed(String term) {
        return term.startsWith("@") || term.startsWith("#");
    }

    /** Um prefixo sozinho, de quem ainda está digitando, não filtra nada. */
    private static List<String> withPrefix(List<String> terms, String prefix) {
        return terms.stream().filter(term -> term.startsWith(prefix) && term.length() > 1).map(term -> term.substring(1)).toList();
    }

    /** Minúsculas e sem acentos. */
    static String normalize(String text) {
        return MARKS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT);
    }

    /** Sem espaços, para que {@code @outromod} ache "Outro Mod". */
    private static String compact(String text) {
        return normalize(text).replace(" ", "");
    }

    public boolean matches(Entry entry) {
        return this.words.stream().allMatch(entry.name::contains)
                && this.mods.stream().allMatch(mod -> entry.mods.stream().anyMatch(name -> name.contains(mod)))
                && this.tags.stream().allMatch(tag -> entry.tags.stream().anyMatch(name -> name.contains(tag)));
    }
}
