package com.terracore.guide;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * Uma página do guia: o que entra, o que sai e o que é preciso saber. Já vem com os itens resolvidos, porque as tags chegam
 * ao cliente depois do índice.
 *
 * @param id           a receita do jogo ou, nas mecânicas do mod, um nome próprio
 * @param width        largura do desenho na grade, ou zero se os ingredientes não têm posição
 * @param inputs       alternativas de cada espaço; uma lista vazia é um espaço vazio do desenho
 * @param outputs      alternativas de cada resultado
 * @param ticks        duração, ou zero
 * @param transferable se a bancada pode ser preenchida com ela
 */
public record GuideRecipe(Identifier id, GuideCategory category, int width, int height, List<List<ItemStackTemplate>> inputs,
                          List<List<ItemStackTemplate>> outputs, int ticks, float experience, boolean transferable, List<Component> notes) {
    /** Espaços que levam algum item. */
    public List<List<ItemStackTemplate>> ingredients() {
        return this.inputs.stream().filter(options -> !options.isEmpty()).toList();
    }

    /** Se cabe em uma bancada deste tamanho. */
    public boolean fits(int gridWidth, int gridHeight) {
        return this.width > 0 ? this.width <= gridWidth && this.height <= gridHeight : this.ingredients().size() <= gridWidth * gridHeight;
    }

    static Builder of(Identifier id, GuideCategory category) {
        return new Builder(id, category);
    }

    static final class Builder {
        private final Identifier id;
        private final GuideCategory category;
        private final List<List<ItemStackTemplate>> inputs = new ArrayList<>();
        private final List<List<ItemStackTemplate>> outputs = new ArrayList<>();
        private final List<Component> notes = new ArrayList<>();
        private int width;
        private int height;
        private int ticks;
        private float experience;
        private boolean transferable;

        private Builder(Identifier id, GuideCategory category) {
            this.id = id;
            this.category = category;
        }

        private static List<ItemStackTemplate> options(Stream<ItemStack> stacks) {
            return stacks.filter(stack -> !stack.isEmpty()).map(ItemStackTemplate::fromNonEmptyStack).distinct().toList();
        }

        Builder shape(int width, int height) {
            this.width = width;
            this.height = height;
            return this;
        }

        Builder input(Stream<ItemStack> alternatives) {
            this.inputs.add(options(alternatives));
            return this;
        }

        Builder input(ItemStack stack) {
            return this.input(Stream.of(stack));
        }

        Builder output(Stream<ItemStack> alternatives) {
            this.outputs.add(options(alternatives));
            return this;
        }

        Builder output(ItemStack stack) {
            return this.output(Stream.of(stack));
        }

        Builder ticks(int ticks) {
            this.ticks = ticks;
            return this;
        }

        Builder experience(float experience) {
            this.experience = experience;
            return this;
        }

        Builder transferable(boolean transferable) {
            this.transferable = transferable;
            return this;
        }

        Builder note(Component note) {
            this.notes.add(note);
            return this;
        }

        /** Se algum resultado existe de fato. Uma tag vazia deixa a receita sem sentido. */
        boolean hasOutput() {
            return this.outputs.stream().anyMatch(options -> !options.isEmpty());
        }

        boolean hasInput() {
            return this.inputs.stream().anyMatch(options -> !options.isEmpty());
        }

        GuideRecipe build() {
            return new GuideRecipe(this.id, this.category, this.width, this.height, List.copyOf(this.inputs), List.copyOf(this.outputs), this.ticks,
                    this.experience, this.transferable, List.copyOf(this.notes));
        }
    }
}
