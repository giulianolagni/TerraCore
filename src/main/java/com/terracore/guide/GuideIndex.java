package com.terracore.guide;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;

/** Todas as páginas do guia, com a busca pelo que cada item faz e pelo que se faz com ele. */
public final class GuideIndex {
    public static final GuideIndex EMPTY = new GuideIndex(List.of());

    private final List<GuideRecipe> recipes;
    private final Map<Item, Set<GuideRecipe>> byOutput = new HashMap<>();
    private final Map<Item, Set<GuideRecipe>> byInput = new HashMap<>();
    private final Map<GuideCategory, List<GuideRecipe>> byCategory = new EnumMap<>(GuideCategory.class);

    public GuideIndex(List<GuideRecipe> recipes) {
        this.recipes = List.copyOf(recipes);
        for (GuideRecipe recipe : this.recipes) {
            index(this.byOutput, recipe.outputs(), recipe);
            index(this.byInput, recipe.inputs(), recipe);
            this.byCategory.computeIfAbsent(recipe.category(), key -> new ArrayList<>()).add(recipe);
        }
    }

    private static void index(Map<Item, Set<GuideRecipe>> map, List<List<ItemStackTemplate>> slots, GuideRecipe recipe) {
        for (List<ItemStackTemplate> options : slots) {
            for (ItemStackTemplate option : options) {
                map.computeIfAbsent(option.item().value(), key -> Collections.newSetFromMap(new IdentityHashMap<>())).add(recipe);
            }
        }
    }

    public List<GuideRecipe> recipes() {
        return this.recipes;
    }

    /** Como obter o item, por aba. */
    public Map<GuideCategory, List<GuideRecipe>> recipesFor(Item item) {
        return this.grouped(this.byOutput.getOrDefault(item, Set.of()), Set.of());
    }

    /** O que se faz com o item, por aba. Uma bancada ou máquina mostra tudo o que é feito nela. */
    public Map<GuideCategory, List<GuideRecipe>> usesOf(Item item) {
        Set<GuideCategory> whole = new LinkedHashSet<>();
        for (GuideCategory category : this.byCategory.keySet()) {
            if (category.stations().contains(item)) {
                whole.add(category);
            }
        }
        return this.grouped(this.byInput.getOrDefault(item, Set.of()), whole);
    }

    /** Agrupa na ordem das abas e, dentro delas, na ordem do índice. */
    private Map<GuideCategory, List<GuideRecipe>> grouped(Collection<GuideRecipe> found, Set<GuideCategory> whole) {
        Map<GuideCategory, List<GuideRecipe>> groups = new EnumMap<>(GuideCategory.class);
        Set<GuideCategory> categories = new LinkedHashSet<>(whole);
        found.forEach(recipe -> categories.add(recipe.category()));
        for (GuideCategory category : categories) {
            List<GuideRecipe> all = this.byCategory.get(category);
            groups.put(category, whole.contains(category) ? List.copyOf(all) : all.stream().filter(found::contains).toList());
        }
        return groups;
    }
}
