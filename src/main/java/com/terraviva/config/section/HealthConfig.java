package com.terraviva.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Sede, doenças, ferimentos e recuperação. */
public final class HealthConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue thirstRateMultiplier;
    public final ModConfigSpec.DoubleValue diseaseChanceMultiplier;
    public final ModConfigSpec.DoubleValue injurySeverityMultiplier;
    public final ModConfigSpec.DoubleValue recoveryRateMultiplier;

    public HealthConfig(ModConfigSpec.Builder builder) {
        super(builder, "health", "Thirst, diseases, injuries and recovery.", "Enables this module.");
        this.thirstRateMultiplier = option(builder, "thirstRateMultiplier", "Scales how fast thirst builds up. 0 disables thirst. 1.0 = default.")
                .defineInRange("thirstRateMultiplier", 1.0, 0.0, 10.0);
        this.diseaseChanceMultiplier = option(builder, "diseaseChanceMultiplier", "Scales the chance of getting sick. 0 disables diseases. 1.0 = default.")
                .defineInRange("diseaseChanceMultiplier", 1.0, 0.0, 10.0);
        this.injurySeverityMultiplier = option(builder, "injurySeverityMultiplier", "Scales how severe injuries are. 1.0 = default.")
                .defineInRange("injurySeverityMultiplier", 1.0, 0.0, 5.0);
        this.recoveryRateMultiplier = option(builder, "recoveryRateMultiplier", "Scales how fast the player recovers from diseases and injuries. 1.0 = default.")
                .defineInRange("recoveryRateMultiplier", 1.0, 0.0, 10.0);
        builder.pop();
    }
}
