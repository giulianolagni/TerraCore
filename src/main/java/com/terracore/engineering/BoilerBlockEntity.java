package com.terracore.engineering;

import com.terracore.config.ServerConfig;
import com.terracore.core.Fuel;
import com.terracore.thermal.ClimateSuit;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Combustível, água e pressão de uma caldeira. Uma vez por segundo ela distribui o calor da rede inteira. */
public final class BoilerBlockEntity extends BlockEntity {
    public static final int WATER_CAPACITY = 8000;
    static final int SOLVE_INTERVAL = 20;

    private final FuelSlot fuel = new FuelSlot();
    private final WaterTank water = new WaterTank();
    private double burnTicks;
    private double heat;
    /** Água já evaporada que ainda não completou um milibalde. */
    private double evaporated;
    private boolean firing = true;
    private long solvedAt = Long.MIN_VALUE;

    public BoilerBlockEntity(BlockPos pos, BlockState state) {
        super(EngineeringContent.BOILER_ENTITY.get(), pos, state);
    }

    ResourceHandler<ItemResource> fuelHandler() {
        return this.fuel;
    }

    ResourceHandler<FluidResource> waterHandler() {
        return this.water;
    }

    /** Fração da pressão máxima. */
    public double pressure() {
        return this.heat / HeatMath.BOILER_CAPACITY;
    }

    public int waterAmount() {
        return this.water.getAmountAsInt(0);
    }

    /** Itens de combustível guardados, sem contar o que já está queimando. */
    public int fuelCount() {
        return this.fuel.getAmountAsInt(0);
    }

    void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        boolean burning = ServerConfig.INSTANCE.engineering.isEnabled() && this.burn(level, pos, state);
        if (state.getValue(BoilerBlock.LIT) != burning) {
            level.setBlockAndUpdate(pos, state.setValue(BoilerBlock.LIT, burning));
        }
        if (level.getGameTime() % SOLVE_INTERVAL == 0 && ServerConfig.INSTANCE.engineering.isEnabled()) {
            this.distribute(level, pos);
            this.setChanged();
        }
    }

    /** Queima por um tick. Sem água ou com a pressão no máximo, o combustível aceso espera em vez de se perder. */
    private boolean burn(ServerLevel level, BlockPos pos, BlockState state) {
        var config = ServerConfig.INSTANCE.engineering;
        this.firing = HeatMath.shouldFire(this.firing, this.heat);
        if (!this.firing || this.waterAmount() == 0) {
            return false;
        }
        if (this.burnTicks <= 0) {
            ItemStack next = ItemUtil.getStack(this.fuel, 0);
            int ticks = Fuel.burnTicks(level, pos, state, next);
            if (ticks <= 0) {
                return false;
            }
            next.shrink(1);
            this.fuel.set(0, ItemResource.of(next), next.getCount());
            this.burnTicks += ticks;
        }
        this.burnTicks -= config.fuelConsumptionMultiplier.getAsDouble();
        double produced = HeatMath.BOILER_OUTPUT_PER_TICK * config.boilerOutputMultiplier.getAsDouble();
        this.heat = Math.min(HeatMath.BOILER_CAPACITY, this.heat + produced);
        this.evaporated += produced / HeatMath.HEAT_PER_WATER;
        int used = Math.min((int) this.evaporated, this.waterAmount());
        if (used > 0) {
            this.evaporated -= used;
            int left = this.waterAmount() - used;
            this.water.set(0, left == 0 ? FluidResource.EMPTY : FluidResource.of(Fluids.WATER), left);
        }
        return true;
    }

    /** Resolve a rede. A primeira caldeira do segundo responde por todas, para que o calor não seja contado duas vezes. */
    private void distribute(ServerLevel level, BlockPos pos) {
        long now = level.getGameTime();
        if (this.solvedAt == now) {
            return;
        }
        this.solvedAt = now;
        HeatGraph network = HeatNetworks.at(level, pos);
        if (network.oversized()) {
            return;
        }
        List<BoilerBlockEntity> boilers = new ArrayList<>();
        network.boilers().forEach(node -> {
            if (level.getBlockEntity(BlockPos.of(node)) instanceof BoilerBlockEntity boiler) {
                boiler.solvedAt = now;
                boilers.add(boiler);
            }
        });
        List<RadiatorBlockEntity> radiators = new ArrayList<>();
        network.radiators().forEach(node -> {
            if (level.getBlockEntity(BlockPos.of(node)) instanceof RadiatorBlockEntity radiator && radiator.isOpen(level)) {
                radiators.add(radiator);
            }
        });
        HeatMath.Flow flow = HeatMath.solve(boilers.stream().mapToDouble(boiler -> boiler.heat).toArray(),
                radiators.stream().mapToDouble(radiator -> radiator.demand(level)).toArray(),
                network.pipes(), HeatMath.PIPE_LOSS * ServerConfig.INSTANCE.engineering.pipeHeatLossMultiplier.getAsDouble());
        for (int i = 0; i < boilers.size(); i++) {
            BoilerBlockEntity boiler = boilers.get(i);
            boiler.heat = Math.max(0, boiler.heat - flow.drained()[i]);
        }
        radiators.forEach(radiator -> radiator.deliver(flow.satisfaction(), now));
    }

    /** Passa para a caldeira o que couber da pilha. */
    boolean addFuel(ServerLevel level, ItemStack stack, Player player) {
        ItemStack held = ItemUtil.getStack(this.fuel, 0);
        if (Fuel.burnTicks(level, this.worldPosition, this.getBlockState(), stack) <= 0
                || !held.isEmpty() && !ItemStack.isSameItemSameComponents(held, stack)) {
            return false;
        }
        int moved = Math.min(stack.getCount(), stack.getMaxStackSize() - held.getCount());
        if (moved <= 0) {
            return false;
        }
        this.fuel.set(0, ItemResource.of(stack), held.getCount() + moved);
        stack.consume(moved, player);
        level.playSound(null, this.worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6F, 0.8F);
        return true;
    }

    /** Enche o traje climatizado com o calor da caldeira. */
    void recharge(ItemStack suit, Player player) {
        double moved = Math.min(this.heat, ClimateSuit.CAPACITY - ClimateSuit.charge(suit));
        if (moved >= 1) {
            this.heat -= (int) moved;
            ClimateSuit.setCharge(suit, ClimateSuit.charge(suit) + (int) moved);
            this.setChanged();
            player.level().playSound(null, this.worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 1.4F);
        }
        player.sendOverlayMessage(Component.translatable("terracore.suit.charge", ClimateSuit.percent(suit)));
    }

    Component report(ServerLevel level) {
        HeatGraph network = HeatNetworks.at(level, this.worldPosition);
        if (network.oversized()) {
            return Component.translatable("terracore.boiler.oversized", ServerConfig.INSTANCE.engineering.maxNetworkSize.getAsInt());
        }
        return Component.translatable("terracore.boiler.report", Math.round(this.pressure() * 100), this.waterAmount(), WATER_CAPACITY,
                this.fuelCount(), network.pipes(), network.radiators().size());
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            Containers.dropItemStack(this.level, pos.getX(), pos.getY(), pos.getZ(), ItemUtil.getStack(this.fuel, 0));
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.fuel.deserialize(input.childOrEmpty("fuel"));
        this.water.deserialize(input.childOrEmpty("water"));
        this.burnTicks = input.getDoubleOr("burn_ticks", 0);
        this.heat = input.getDoubleOr("heat", 0);
        this.firing = input.getBooleanOr("firing", true);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.fuel.serialize(output.child("fuel"));
        this.water.serialize(output.child("water"));
        output.putDouble("burn_ticks", this.burnTicks);
        output.putDouble("heat", this.heat);
        output.putBoolean("firing", this.firing);
    }

    /** Aceita combustível de funis, mas não o devolve. */
    private final class FuelSlot extends ItemStacksResourceHandler {
        private FuelSlot() {
            super(1);
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return resource.is(EngineeringContent.HEATING_FUEL);
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        protected void onContentsChanged(int index, ItemStack previous) {
            BoilerBlockEntity.this.setChanged();
        }
    }

    private final class WaterTank extends FluidStacksResourceHandler {
        private WaterTank() {
            super(1, WATER_CAPACITY);
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return resource.is(Fluids.WATER);
        }

        @Override
        protected void onContentsChanged(int index, FluidStack previous) {
            BoilerBlockEntity.this.setChanged();
        }
    }
}
