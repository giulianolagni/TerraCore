package com.terracore.instrument;

import com.terracore.config.ServerConfig;
import com.terracore.disaster.ForecastText;
import com.terracore.season.SeasonDate;
import com.terracore.season.SeasonPhase;
import com.terracore.season.SeasonState;
import com.terracore.season.Seasons;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** Mostra a fase da estação na folha e, com um clique, a data e a previsão. */
public final class WallCalendarBlock extends WallInstrumentBlock {
    /** A fase do ano, de 1 a 12, ou 0 em branco onde não há estações. */
    public static final IntegerProperty PAGE = IntegerProperty.create("page", 0, SeasonPhase.COUNT);
    private static final int BLANK = 0;
    private static final int UPDATE_INTERVAL = 20;

    WallCalendarBlock(BlockBehaviour.Properties properties) {
        super(properties, Block.boxZ(12, 1, 15, 15, 16));
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PAGE, BLANK));
    }

    private static int page(Level level) {
        SeasonState season = Seasons.get(level);
        return season.active() ? season.phase().ordinal() + 1 : BLANK;
    }

    private static void tick(Level level, BlockPos pos, BlockState state, WallCalendarBlockEntity calendar) {
        if (level.getGameTime() % UPDATE_INTERVAL == 0) {
            int page = page(level);
            if (state.getValue(PAGE) != page) {
                level.setBlock(pos, state.setValue(PAGE, page), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        @Nullable BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(PAGE, page(context.getLevel()));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            if (page(level) == BLANK) {
                player.sendOverlayMessage(Component.translatable("terracore.calendar.blank"));
            } else {
                report(serverLevel).forEach(player::sendSystemMessage);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** A data, a próxima estação e, com o módulo de desastres ligado, a previsão. */
    public static List<Component> report(ServerLevel level) {
        SeasonDate date = Seasons.date(level.getServer());
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("terracore.calendar.date", date.phase().getTranslatedName(), date.dayOfYear(), date.daysPerYear(), date.year())
                .withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("terracore.calendar.next_season", date.phase().season().next().getTranslatedName(), date.daysUntilNextSeason()));
        if (ServerConfig.INSTANCE.disaster.isEnabled()) {
            lines.addAll(ForecastText.upcoming(level));
        }
        return lines;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WallCalendarBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, InstrumentContent.WALL_CALENDAR_ENTITY.get(), WallCalendarBlock::tick);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PAGE);
    }
}
