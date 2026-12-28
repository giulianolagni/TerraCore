package com.terracore.shelter;

import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

/** O que a varredura de cômodos precisa saber do mundo. As posições usam o formato de {@code BlockPos#asLong}. */
interface AirGrid {
    /** Se a posição pode ser consultada sem carregar chunks. */
    boolean isLoaded(long pos);

    /** Se o ar passa da célula para a vizinha nessa direção. */
    boolean flows(long from, Direction direction);

    /** Se não há nada entre a célula e o céu. */
    boolean seesSky(long pos);

    /** Isolamento, de 0 a 1, do material que impede o ar de sair da célula nessa direção. */
    double insulation(long from, Direction direction);

    @Nullable ThermalBlock thermalBlock(long pos);
}
