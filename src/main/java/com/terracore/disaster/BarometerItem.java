package com.terracore.disaster;

import com.terracore.config.ServerConfig;
import com.terracore.season.Seasons;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Mostra a pressão do ar. Ela muda na metade final do prazo da estação meteorológica: cai antes de tempestades,
 * vendavais e nevascas, e sobe antes de uma onda de calor. O instrumento não diz qual evento vem.
 */
public final class BarometerItem extends Item {
    private static final int COOLDOWN_TICKS = 20;
    private static final int RAIN_PRESSURE = -8;
    private static final int THUNDER_PRESSURE = -14;

    BarometerItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel serverLevel) {
            player.sendOverlayMessage(Seasons.hasSeasons(level) ? read(serverLevel).describe() : Component.translatable("terracore.barometer.no_reading"));
            player.getCooldowns().addCooldown(player.getItemInHand(hand), COOLDOWN_TICKS);
            level.playSound(null, player.blockPosition(), SoundEvents.SPYGLASS_USE, SoundSource.PLAYERS, 0.6F, 1.2F);
        }
        return InteractionResult.SUCCESS;
    }

    /** Leitura do instrumento na dimensão. */
    public static Reading read(ServerLevel level) {
        int weather = level.isThundering() ? THUNDER_PRESSURE : level.isRaining() ? RAIN_PRESSURE : 0;
        if (ServerConfig.INSTANCE.disaster.isEnabled()) {
            Optional<ActiveDisaster> active = Disasters.get(level).active();
            if (active.isPresent()) {
                int change = active.get().type().pressureChange();
                return new Reading(ForecastMath.NORMAL_PRESSURE + change, Trend.STEADY);
            }
            long horizon = Disasters.forecastHorizon() / 2;
            List<PlannedDisaster> forecast = Disasters.forecast(level.getServer(), horizon);
            if (!forecast.isEmpty()) {
                PlannedDisaster next = forecast.getFirst();
                int pressure = ForecastMath.pressure(next.type(), next.ticksUntil(Seasons.clockTicks(level.getServer())), horizon);
                return next.type().pressureChange() < 0
                        ? new Reading(Math.min(pressure, ForecastMath.NORMAL_PRESSURE + weather), Trend.FALLING)
                        : new Reading(pressure, Trend.RISING);
            }
        }
        return new Reading(ForecastMath.NORMAL_PRESSURE + weather, Trend.STEADY);
    }

    /** @param pressure em hPa */
    public record Reading(int pressure, Trend trend) {
        Component describe() {
            return Component.translatable("terracore.barometer.reading", this.pressure,
                    Component.translatable("terracore.barometer." + this.trend.name().toLowerCase(Locale.ROOT)));
        }
    }

    public enum Trend {
        FALLING, STEADY, RISING
    }
}
