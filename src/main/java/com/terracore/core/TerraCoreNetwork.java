package com.terracore.core;

/** Convenções de rede do mod. Cada módulo registra os próprios payloads com esta versão. */
public final class TerraCoreNetwork {
    /** Aumente a cada quebra de formato: clientes e servidores com versões diferentes não se conectam. */
    public static final String PROTOCOL_VERSION = "4";

    private TerraCoreNetwork() {
    }
}
