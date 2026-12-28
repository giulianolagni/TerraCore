package com.terracore.engineering;

/** O que a busca da rede precisa saber do mundo. As posições seguem o formato de {@code BlockPos#asLong}. */
interface HeatGrid {
    HeatNode nodeAt(long pos);
}
