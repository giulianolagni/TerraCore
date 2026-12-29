package com.terracore.engineering;

import com.terracore.climate.Climate;
import com.terracore.config.ServerConfig;
import com.terracore.core.HeatZones;
import com.terracore.season.SurfaceUpdater;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Calor que um radiador recebe da rede e a zona aquecida que ele mantém. */
public final class RadiatorBlockEntity extends BlockEntity {
    static final int STEPS = 4;
    private static final int DEFAULT_STEP = 1;
    private static final int INTERVAL_TICKS = 10;
    /** Uma falha de um segundo na rede não desliga o radiador. */
    private static final int DELIVERY_LIFETIME = 2 * BoilerBlockEntity.SOLVE_INTERVAL;
    /** A cada intervalo, derrete uma coluna em cada tantas da área. */
    private static final int COLUMNS_PER_ATTEMPT = 16;

    private int step = DEFAULT_STEP;
    private double strength;
    private long deliveredAt = Long.MIN_VALUE;

    public RadiatorBlockEntity(BlockPos pos, BlockState state) {
        super(EngineeringContent.RADIATOR_ENTITY.get(), pos, state);
    }

    public int radius() {
        return HeatMath.radiatorRadius(this.step, STEPS, ServerConfig.INSTANCE.engineering.maxRadiatorRadius.getAsInt());
    }

    /** Escolhe o próximo raio. Depois do maior, volta ao menor. */
    public void cycleRadius() {
        this.step = (this.step + 1) % STEPS;
        this.setChanged();
    }

    /** Parte do calor pedido que a rede entrega, de 0 a 1. */
    public double heat() {
        return this.strength;
    }

    /** Um sinal de redstone fecha a válvula. */
    public boolean isOpen(ServerLevel level) {
        return !level.hasNeighborSignal(this.worldPosition);
    }

    double demand(ServerLevel level) {
        // O ar de fora, sem contar o próprio aquecimento: senão o pedido oscilaria.
        return HeatMath.radiatorDemand(this.radius(), Climate.airTemperature(level, this.worldPosition.above()),
                ServerConfig.INSTANCE.engineering.radiatorTargetCelsius.getAsDouble());
    }

    void deliver(double fraction, long now) {
        this.strength = fraction;
        this.deliveredAt = now;
    }

    void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        long now = level.getGameTime();
        if (now % INTERVAL_TICKS != 0) {
            return;
        }
        boolean supplied = this.deliveredAt != Long.MIN_VALUE && now >= this.deliveredAt && now - this.deliveredAt < DELIVERY_LIFETIME;
        if (!supplied || !ServerConfig.INSTANCE.engineering.isEnabled() || !this.isOpen(level)) {
            this.strength = 0;
        }
        boolean active = this.strength > 0;
        if (active) {
            HeatZones.publish(level, pos, this.radius(), this.strength, ServerConfig.INSTANCE.engineering.radiatorTargetCelsius.getAsDouble());
        } else {
            HeatZones.remove(level, pos);
        }
        if (state.getValue(RadiatorBlock.LIT) != active) {
            level.setBlockAndUpdate(pos, state.setValue(RadiatorBlock.LIT, active));
        }
        if (this.strength >= HeatZones.THAWING_STRENGTH) {
            this.thaw(level, pos, level.getRandom());
        }
    }

    /** Derrete neve e gelo em colunas sorteadas da área, inclusive debaixo de telhados. */
    private void thaw(ServerLevel level, BlockPos center, RandomSource random) {
        int radius = this.radius();
        int attempts = Math.max(1, (int) (Math.PI * radius * radius / COLUMNS_PER_ATTEMPT));
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < attempts; i++) {
            int dx = random.nextIntBetweenInclusive(-radius, radius);
            int dz = random.nextIntBetweenInclusive(-radius, radius);
            int reach = (int) Math.sqrt(radius * radius - dx * dx - dz * dz);
            if (dx * dx + dz * dz > radius * radius || !level.isAreaLoaded(center.offset(dx, 0, dz), 1)) {
                continue;
            }
            for (int dy = reach; dy >= -reach; dy--) {
                thawBlock(level, cursor.setWithOffset(center, dx, dy, dz));
            }
        }
    }

    private static void thawBlock(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.SNOW)) {
            int layers = state.getValue(SnowLayerBlock.LAYERS);
            level.setBlockAndUpdate(pos, layers == 1 ? Blocks.AIR.defaultBlockState() : state.setValue(SnowLayerBlock.LAYERS, layers - 1));
        } else if (state.is(Blocks.ICE) && SurfaceUpdater.isContained(level, pos)) {
            level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        }
    }

    Component report(ServerLevel level) {
        return !this.isOpen(level)
                ? Component.translatable("terracore.radiator.closed", this.radius())
                : Component.translatable("terracore.radiator.report", this.radius(), Math.round(this.strength * 100));
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        // No cliente este método roda em outra thread, e as zonas são só do servidor.
        if (this.level instanceof ServerLevel serverLevel) {
            HeatZones.remove(serverLevel, this.worldPosition);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.step = Math.clamp(input.getIntOr("step", DEFAULT_STEP), 0, STEPS - 1);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("step", this.step);
    }
}
