package com.terracore.food;

/** O que o preparo está fazendo ou esperando, para a tela explicar ao jogador. */
public enum PreparationStatus {
    /** Nada nos espaços de ingredientes. */
    EMPTY("empty"),
    /** Os ingredientes não formam uma receita. */
    NO_RECIPE("no_recipe"),
    NEEDS_FIRE("needs_fire"),
    /** Uma receita gelada sobre o fogo. */
    TOO_HOT("too_hot"),
    /** Falta a tigela, a garrafa ou o pote. */
    NEEDS_CONTAINER("needs_container"),
    OUTPUT_FULL("output_full"),
    WORKING("working");

    private final String key;

    PreparationStatus(String name) {
        this.key = "terracore.preparation." + name;
    }

    public String translationKey() {
        return this.key;
    }
}
