package com.terraviva.engineering;

/** Papel de um bloco na rede de calor. Dois nós vizinhos por uma face estão sempre ligados. */
public enum HeatNode {
    /** Não faz parte de rede alguma. */
    NONE,
    PIPE,
    BOILER,
    RADIATOR,
    /** Chunk não carregado: a rede para ali e é refeita quando ele chegar. */
    UNLOADED
}
