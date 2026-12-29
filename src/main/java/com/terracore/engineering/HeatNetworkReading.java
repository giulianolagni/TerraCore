package com.terracore.engineering;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Resumo da rede de calor que passa por um bloco.
 *
 * @param pressure  pressão média das caldeiras, de 0 a 1
 * @param oversized se passou do limite da config e por isso não conduz
 */
public record HeatNetworkReading(int boilers, int pipes, int radiators, double pressure, boolean oversized) {
    public static HeatNetworkReading at(ServerLevel level, BlockPos pos) {
        HeatGraph network = HeatNetworks.at(level, pos);
        double pressure = network.boilers().longStream().mapToObj(BlockPos::of).map(level::getBlockEntity).filter(BoilerBlockEntity.class::isInstance)
                .mapToDouble(boiler -> ((BoilerBlockEntity) boiler).pressure()).average().orElse(0);
        return new HeatNetworkReading(network.boilers().size(), network.pipes(), network.radiators().size(), pressure, network.oversized());
    }
}
