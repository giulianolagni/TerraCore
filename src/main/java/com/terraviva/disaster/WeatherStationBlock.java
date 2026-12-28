package com.terraviva.disaster;

import com.terraviva.climate.Climate;
import com.terraviva.climate.ExtremeWeather;
import com.terraviva.config.ServerConfig;
import com.terraviva.season.Seasons;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Prevê os eventos com a antecedência da config. O sinal de redstone cresce de 1 a 14 enquanto o evento se aproxima e
 * vale 15 durante ele; um comparador lê qual é o evento, de 1 a 4. Só funciona a céu aberto.
 */
public final class WeatherStationBlock extends BaseEntityBlock {
    public static final IntegerProperty POWER = BlockStateProperties.POWER;
    private static final int UPDATE_INTERVAL = 20;
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

    WeatherStationBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(POWER, 0));
    }

    /** Se a estação enxerga o céu e há o que prever nesta dimensão. */
    private static boolean works(Level level, BlockPos pos) {
        return ServerConfig.INSTANCE.disaster.isEnabled() && Seasons.hasSeasons(level) && Climate.isUnderOpenSky(level, pos.above());
    }

    private static void tick(Level level, BlockPos pos, BlockState state, WeatherStationBlockEntity station) {
        if (level.getGameTime() % UPDATE_INTERVAL == 0 && level instanceof ServerLevel serverLevel) {
            update(serverLevel, pos, state, station);
        }
    }

    static void update(ServerLevel level, BlockPos pos, BlockState state, WeatherStationBlockEntity station) {
        int power = 0;
        int event = 0;
        if (works(level, pos)) {
            Optional<ActiveDisaster> active = Disasters.get(level).active();
            long horizon = Disasters.forecastHorizon();
            List<PlannedDisaster> forecast = Disasters.forecast(level.getServer(), horizon);
            if (active.isPresent()) {
                power = ForecastMath.ACTIVE_SIGNAL;
                event = signal(active.get().type());
            } else if (!forecast.isEmpty()) {
                PlannedDisaster next = forecast.getFirst();
                power = ForecastMath.warningSignal(next.ticksUntil(Seasons.clockTicks(level.getServer())), horizon);
                event = signal(next.type());
            }
        }
        station.setEvent(event);
        if (state.getValue(POWER) != power) {
            level.setBlockAndUpdate(pos, state.setValue(POWER, power));
        }
    }

    /** Leitura do comparador: 1 monção, 2 onda de calor, 3 vendaval, 4 nevasca. */
    static int signal(DisasterType type) {
        return type.ordinal() + 1;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!ServerConfig.INSTANCE.disaster.isEnabled()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel) {
            if (works(level, pos)) {
                report(serverLevel, pos).forEach(player::sendSystemMessage);
            } else {
                player.sendOverlayMessage(Component.translatable("terraviva.station.blocked"));
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static List<Component> report(ServerLevel level, BlockPos pos) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("terraviva.station.now", Math.round(Climate.airTemperature(level, pos.above())),
                BarometerItem.read(level).pressure(), Math.round(ExtremeWeather.get(level).wind().kilometersPerHour())).withStyle(ChatFormatting.GOLD));
        Disasters.get(level).active().ifPresent(active -> lines.add(ForecastText.active(active, level.getGameTime())));
        long clock = Seasons.clockTicks(level.getServer());
        List<PlannedDisaster> forecast = Disasters.forecast(level.getServer(), Disasters.forecastHorizon());
        forecast.forEach(event -> lines.add(ForecastText.planned(event, clock)));
        if (forecast.isEmpty()) {
            lines.add(Component.translatable("terraviva.station.clear", ServerConfig.INSTANCE.disaster.forecastDays.getAsInt()));
        }
        return lines;
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int ownSignal(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(POWER);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof WeatherStationBlockEntity station ? station.event() : 0;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WeatherStationBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, DisasterContent.WEATHER_STATION_ENTITY.get(), WeatherStationBlock::tick);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWER);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
