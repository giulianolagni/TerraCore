package com.terracore.config.section;

import com.terracore.TerraCore;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Base de toda seção de config: abre a seção no builder e define o toggle {@code enabled}.
 * A subclasse define as próprias opções no construtor e fecha a seção com {@code builder.pop()}.
 */
public abstract class ConfigSection {
    private static final String TRANSLATION_PREFIX = TerraCore.MOD_ID + ".configuration.";

    public final ModConfigSpec.BooleanValue enabled;
    private final String name;

    protected ConfigSection(ModConfigSpec.Builder builder, String name, String comment, String enabledComment) {
        this.name = name;
        builder.comment(comment).translation(TRANSLATION_PREFIX + name).push(name);
        this.enabled = option(builder, "enabled", enabledComment).define("enabled", true);
    }

    /** Nome da seção no arquivo TOML. */
    public final String name() {
        return this.name;
    }

    /**
     * Lê o toggle da seção.
     *
     * @throws IllegalStateException se o arquivo de config ainda não foi carregado
     */
    public final boolean isEnabled() {
        return this.enabled.getAsBoolean();
    }

    protected final ModConfigSpec.Builder option(ModConfigSpec.Builder builder, String key, String comment) {
        return builder.comment(comment).translation(TRANSLATION_PREFIX + this.name + "." + key);
    }
}
