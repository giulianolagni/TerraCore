package com.terraviva.forge;

import com.terraviva.config.ServerConfig;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.phys.Vec3;

/** Fogo da forja. Só guarda por quanto tempo ele ainda queima: a peça aquecida fica na mão do jogador. */
public final class ForgeBlockEntity extends BlockEntity {
    /** Cabem quatro carvões de cada vez. Um combustível maior só entra com a forja apagada. */
    private static final int MAX_BURN_TICKS = 6400;

    private double burnTicks;

    public ForgeBlockEntity(BlockPos pos, BlockState state) {
        super(ForgeContent.FORGE_ENTITY.get(), pos, state);
    }

    void serverTick(Level level, BlockPos pos, BlockState state) {
        if (this.burnTicks > 0) {
            this.burnTicks = Math.max(0, this.burnTicks - ServerConfig.INSTANCE.forge.fuelConsumptionMultiplier.getAsDouble());
            this.setChanged();
        }
        boolean burning = this.burnTicks > 0;
        if (state.getValue(ForgeBlock.LIT) != burning) {
            level.setBlockAndUpdate(pos, state.setValue(ForgeBlock.LIT, burning));
        }
    }

    /** Alimenta o fogo com um item da pilha. Devolve falso se não couber mais. */
    boolean addFuel(ServerLevel level, ItemStack fuel, Player player) {
        int ticks = ResolvableInt.getFromItem(fuel, DataComponents.COOKING_FUEL, CookingFuel::burnTime, this.lootContext(level), 0);
        if (ticks <= 0 || this.burnTicks > 0 && this.burnTicks + ticks > MAX_BURN_TICKS) {
            return false;
        }
        this.burnTicks += ticks;
        fuel.consume(1, player);
        this.setChanged();
        level.setBlockAndUpdate(this.worldPosition, this.getBlockState().setValue(ForgeBlock.LIT, true));
        level.playSound(null, this.worldPosition, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.7F, 0.8F);
        return true;
    }

    private LootContext lootContext(ServerLevel level) {
        return new LootContext.Builder(new LootParams.Builder(level)
                .withParameter(LootContextParams.BLOCK_STATE, this.getBlockState())
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(this.worldPosition))
                .create(LootContextParamSets.BLOCK_INTERACT)).create(Optional.empty());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.burnTicks = input.getDoubleOr("burn_ticks", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putDouble("burn_ticks", this.burnTicks);
    }
}
