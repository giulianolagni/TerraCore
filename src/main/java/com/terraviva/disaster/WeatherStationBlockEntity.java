package com.terraviva.disaster;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Guarda a leitura do comparador, para que ele também seja avisado quando só o tipo do evento muda. */
public final class WeatherStationBlockEntity extends BlockEntity {
    private int event;

    WeatherStationBlockEntity(BlockPos pos, BlockState state) {
        super(DisasterContent.WEATHER_STATION_ENTITY.get(), pos, state);
    }

    int event() {
        return this.event;
    }

    void setEvent(int event) {
        if (event != this.event) {
            this.event = event;
            // Marca o chunk como alterado e avisa os comparadores vizinhos.
            this.setChanged();
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("event", this.event);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.event = input.getIntOr("event", 0);
    }
}
