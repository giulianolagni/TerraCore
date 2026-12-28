package com.terraviva.client;

import com.terraviva.config.ClientConfig;
import com.terraviva.config.ServerConfig;
import com.terraviva.health.VitalsPayload;
import com.terraviva.thermal.ThermalStage;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jspecify.annotations.Nullable;

/** Tremor leve da câmera quando o jogador passa frio, em acessos curtos para não cansar. */
final class Shivering {
    private static final double DEGREES_PER_STAGE = 0.12;
    private static final double SPEED = 2.4;
    private static final int CYCLE_TICKS = 80;
    private static final int BURST_TICKS = 24;

    private Shivering() {
    }

    static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        var config = ClientConfig.INSTANCE.visual;
        double strength = config.cameraShakeMultiplier.getAsDouble();
        @Nullable VitalsPayload vitals = ClientVitals.get();
        Minecraft minecraft = Minecraft.getInstance();
        if (vitals == null || minecraft.player == null || strength == 0 || !config.isEnabled() || !ServerConfig.INSTANCE.thermal.isEnabled()) {
            return;
        }
        ThermalStage stage = ThermalStage.of(vitals.bodyCelsius());
        if (stage.isCold()) {
            double time = minecraft.player.tickCount + event.getPartialTick();
            double shake = envelope(time) * stage.severity() * DEGREES_PER_STAGE * strength;
            event.setYaw((float) (event.getYaw() + Math.sin(time * SPEED) * shake));
            event.setRoll((float) (event.getRoll() + Math.sin(time * SPEED * 1.3) * shake));
        }
    }

    /** Intensidade do acesso: sobe e desce suavemente e fica em zero no resto do ciclo. */
    static double envelope(double ticks) {
        double position = ticks % CYCLE_TICKS;
        return position < BURST_TICKS ? Math.sin(Math.PI * position / BURST_TICKS) : 0;
    }
}
