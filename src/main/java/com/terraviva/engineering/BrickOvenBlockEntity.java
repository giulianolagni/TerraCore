package com.terraviva.engineering;

import com.terraviva.config.ServerConfig;
import com.terraviva.core.Fuel;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmokingRecipe;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Fogo, calor guardado e comida do forno. O calor é compensado quando o chunk volta a ser carregado. */
public final class BrickOvenBlockEntity extends BlockEntity {
    private static final int SLOTS = 4;
    /** Cabem quatro carvões. Um combustível maior só entra com o forno apagado. */
    private static final double MAX_BURN_TICKS = 6400;
    private static final int INTERVAL_TICKS = 10;
    private static final long UNKNOWN = -1;

    private OvenMath.State state = new OvenMath.State(0, 0);
    private long lastUpdate = UNKNOWN;
    private final NonNullList<ItemStack> food = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private final int[] progress = new int[SLOTS];

    public BrickOvenBlockEntity(BlockPos pos, BlockState state) {
        super(EngineeringContent.BRICK_OVEN_ENTITY.get(), pos, state);
    }

    /** Calor guardado nos tijolos, de 0 a 1. */
    public double heat() {
        return this.state.heat();
    }

    void serverTick(ServerLevel level, BlockPos pos, BlockState block) {
        long now = level.getGameTime();
        if (now % INTERVAL_TICKS != 0) {
            return;
        }
        var config = ServerConfig.INSTANCE.engineering;
        long elapsed = this.lastUpdate == UNKNOWN ? INTERVAL_TICKS : Math.max(0, now - this.lastUpdate);
        this.lastUpdate = now;
        if (config.isEnabled()) {
            this.advance(elapsed);
            this.cook(level, pos);
        }
        this.updateBlock(level, pos, block);
        if (this.state.heat() > 0 || this.state.burnTicks() > 0) {
            this.setChanged();
        }
    }

    /** Passa o tempo do forno. Os testes também o usam, para não esperar horas. */
    public void advance(long ticks) {
        var config = ServerConfig.INSTANCE.engineering;
        this.state = OvenMath.advance(this.state, ticks, config.fuelConsumptionMultiplier.getAsDouble(), config.heatRetentionMultiplier.getAsDouble());
    }

    private void updateBlock(ServerLevel level, BlockPos pos, BlockState block) {
        boolean enabled = ServerConfig.INSTANCE.engineering.isEnabled();
        BlockState updated = block.setValue(BrickOvenBlock.LIT, enabled && this.state.burnTicks() > 0)
                .setValue(BrickOvenBlock.WARMTH, enabled ? OvenMath.warmth(this.state) : 0);
        if (updated != block) {
            level.setBlockAndUpdate(pos, updated);
        }
    }

    private void cook(ServerLevel level, BlockPos pos) {
        int gained = (int) (INTERVAL_TICKS * OvenMath.cookingSpeed(OvenMath.warmth(this.state)));
        for (int slot = 0; slot < SLOTS && gained > 0; slot++) {
            ItemStack raw = this.food.get(slot);
            if (raw.isEmpty()) {
                continue;
            }
            SingleRecipeInput input = new SingleRecipeInput(raw);
            Optional<RecipeHolder<SmokingRecipe>> recipe = recipe(level, input);
            this.progress[slot] += gained;
            // Se um datapack tirou a receita no meio do caminho, a comida volta como entrou.
            if (recipe.isEmpty() || this.progress[slot] >= recipe.get().value().cookingTime()) {
                this.food.set(slot, ItemStack.EMPTY);
                this.progress[slot] = 0;
                Containers.dropItemStack(level, pos.getX(), pos.getY() + 1, pos.getZ(), recipe.map(found -> found.value().assemble(input)).orElse(raw));
                this.setChanged();
            }
        }
    }

    private static Optional<RecipeHolder<SmokingRecipe>> recipe(ServerLevel level, SingleRecipeInput input) {
        return level.recipeAccess().getRecipeFor(RecipeType.SMOKING, input, level);
    }

    boolean addFuel(ServerLevel level, ItemStack fuel, Player player) {
        int ticks = Fuel.burnTicks(level, this.worldPosition, this.getBlockState(), fuel);
        if (ticks <= 0 || this.state.burnTicks() > 0 && this.state.burnTicks() + ticks > MAX_BURN_TICKS) {
            return false;
        }
        this.state = new OvenMath.State(this.state.burnTicks() + ticks, this.state.heat());
        fuel.consume(1, player);
        this.setChanged();
        this.updateBlock(level, this.worldPosition, this.getBlockState());
        level.playSound(null, this.worldPosition, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6F, 0.8F);
        return true;
    }

    /** Põe um alimento no forno. Aceita o que o defumador do jogo assa. */
    boolean addFood(ServerLevel level, ItemStack stack, Player player) {
        int slot = this.food.indexOf(ItemStack.EMPTY);
        if (slot < 0 || recipe(level, new SingleRecipeInput(stack)).isEmpty()) {
            return false;
        }
        this.food.set(slot, stack.consumeAndReturn(1, player));
        this.progress[slot] = 0;
        this.setChanged();
        level.playSound(null, this.worldPosition, SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.4F, 1.2F);
        player.sendOverlayMessage(this.report());
        return true;
    }

    Component report() {
        long baking = this.food.stream().filter(stack -> !stack.isEmpty()).count();
        return Component.translatable("terraviva.oven.report", Math.round(this.state.heat() * 100), baking, SLOTS);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState block) {
        super.preRemoveSideEffects(pos, block);
        if (this.level != null) {
            Containers.dropContents(this.level, pos, this.food);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.state = new OvenMath.State(input.getDoubleOr("burn_ticks", 0), input.getDoubleOr("heat", 0));
        this.lastUpdate = input.getLongOr("last_update", UNKNOWN);
        this.food.clear();
        ContainerHelper.loadAllItems(input, this.food);
        input.getIntArray("progress").ifPresent(saved -> System.arraycopy(saved, 0, this.progress, 0, Math.min(saved.length, SLOTS)));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putDouble("burn_ticks", this.state.burnTicks());
        output.putDouble("heat", this.state.heat());
        output.putLong("last_update", this.lastUpdate);
        ContainerHelper.saveAllItems(output, this.food);
        output.putIntArray("progress", this.progress);
    }
}
