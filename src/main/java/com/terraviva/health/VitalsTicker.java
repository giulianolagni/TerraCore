package com.terraviva.health;

import com.terraviva.agriculture.Greenhouses;
import com.terraviva.climate.Climate;
import com.terraviva.config.ServerConfig;
import com.terraviva.core.Hardship;
import com.terraviva.core.HeatZones;
import com.terraviva.core.TerraVivaNetwork;
import com.terraviva.food.Diet;
import com.terraviva.shelter.ShelterState;
import com.terraviva.shelter.Shelters;
import com.terraviva.shelter.SmokeHazard;
import com.terraviva.thermal.BodyMath;
import com.terraviva.thermal.BodyTemperature;
import com.terraviva.thermal.Clothing;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/**
 * Atualiza as necessidades de cada jogador na ordem em que uma depende da outra (abrigo, corpo, fumaça, sede, dieta e
 * ferimentos) e envia o resultado ao cliente.
 */
public final class VitalsTicker {
    private static final int SECOND = 20;
    private static final double HAND_SIP = 2;
    private static final int HAND_SIP_COOLDOWN_TICKS = 8;

    /** Só em memória: um jogador que entra ou renasce começa do zero e recebe tudo de novo. */
    private static final Supplier<AttachmentType<Monitor>> MONITOR = Thirst.ATTACHMENT_TYPES.register("vitals_monitor",
            () -> AttachmentType.builder(() -> new Monitor()).build());

    private VitalsTicker() {
    }

    public static void register(IEventBus modBus) {
        HealthContent.register(modBus);
        Injuries.register();
        Thirst.ATTACHMENT_TYPES.register(modBus);
        modBus.addListener(VitalsTicker::registerPayloads);
        NeoForge.EVENT_BUS.addListener(VitalsTicker::onServerTick);
        NeoForge.EVENT_BUS.addListener(VitalsTicker::onFinishUsing);
        NeoForge.EVENT_BUS.addListener(VitalsTicker::onChangedDimension);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(TerraVivaNetwork.PROTOCOL_VERSION)
                .playToClient(VitalsPayload.TYPE, VitalsPayload.STREAM_CODEC)
                .playToServer(DrinkWaterPayload.TYPE, DrinkWaterPayload.STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        drinkFromHands(player);
                    }
                });
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().tickRateManager().runsNormally()) {
            event.getServer().getPlayerList().getPlayers().forEach(VitalsTicker::tick);
        }
    }

    private static void tick(ServerPlayer player) {
        BodyTemperature.tickDamage(player);
        Diet.tickRegeneration(player);
        // O id distribui os jogadores entre os ticks.
        int tick = player.tickCount + player.getId();
        int bodyInterval = ServerConfig.INSTANCE.thermal.updateIntervalTicks.getAsInt();
        boolean updatesBody = tick % bodyInterval == 0;
        boolean updatesNeeds = tick % SECOND == 0;
        if (!player.isAlive() || !updatesBody && !updatesNeeds) {
            return;
        }
        Monitor monitor = player.getData(MONITOR);
        ShelterState shelter = Shelters.of(player);
        double outdoors = HeatZones.warm(player.level(), player.blockPosition(), monitor.outdoors(player));
        if (updatesBody) {
            BodyTemperature.update(player, outdoors, shelter, Diet.thermalTolerance(player) - Injuries.thermalPenalty(player),
                    (double) bodyInterval / SECOND);
        }
        double surroundings = BodyMath.surroundings(outdoors, shelter);
        if (updatesNeeds) {
            SmokeHazard.update(player, shelter, 1);
            Thirst.update(player, surroundings, Climate.dryness(player.level(), player.blockPosition()), 1);
            Thirst.tickDamage(player, tick / SECOND);
            Diet.update(player, 1);
            // Os olhos, como nos abrigos: os pés podem estar em um bloco que ocupa a célula.
            monitor.greenhouse = Greenhouses.covers(player.level(), BlockPos.containing(player.getEyePosition()));
            Injuries.update(player, wetness(player), surroundings + Clothing.wornBy(player).cold(), tick / SECOND);
        }
        monitor.sync(player, VitalsPayload.of(surroundings, BodyTemperature.of(player), shelter, monitor.greenhouse, Shelters.smokeExposure(player),
                Thirst.of(player), Diet.of(player)));
    }

    /** Com o módulo térmico desligado não há roupa molhada, e só conta estar na água ou na chuva agora. */
    private static double wetness(ServerPlayer player) {
        return ServerConfig.INSTANCE.thermal.isEnabled() ? BodyTemperature.of(player).wetness() : player.isInWaterOrRain() ? 1 : 0;
    }

    /** O cliente recria o mundo ao trocar de dimensão, e o ar de lá é outro. */
    private static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        event.getEntity().removeData(MONITOR);
    }

    private static void onFinishUsing(LivingEntityUseItemEvent.Finish event) {
        ItemStack stack = event.getItem();
        if (event.getEntity() instanceof ServerPlayer player && !stack.isEmpty()) {
            @Nullable Float hydration = stack.typeHolder().getData(HealthContent.HYDRATION);
            if (hydration != null) {
                Thirst.drink(player, hydration, !WaterContent.of(stack).isRaw());
            }
        }
    }

    /** Bebe da fonte de água à frente, com a mão vazia. Devolve se bebeu. */
    public static boolean drinkFromHands(ServerPlayer player) {
        Monitor monitor = player.getData(MONITOR);
        long now = player.level().getGameTime();
        if (!Thirst.isEnabled() || !Hardship.appliesTo(player) || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()
                || now < monitor.nextSip || Thirst.of(player) >= HydrationMath.MAX || !isFacingWater(player)) {
            return false;
        }
        monitor.nextSip = now + HAND_SIP_COOLDOWN_TICKS;
        Thirst.drink(player, HAND_SIP, false);
        player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.5F, 1);
        return true;
    }

    private static boolean isFacingWater(ServerPlayer player) {
        BlockHitResult hit = Item.getPlayerPOVHitResult(player.level(), player, ClipContext.Fluid.SOURCE_ONLY);
        return hit.getType() == HitResult.Type.BLOCK && player.level().getFluidState(hit.getBlockPos()).is(FluidTags.WATER);
    }

    /** Memória de curto prazo de um jogador. */
    private static final class Monitor {
        private static final int STALE_DISTANCE_SQR = 6 * 6;

        private double air;
        private long sampledAt = Long.MIN_VALUE;
        private BlockPos sampledFrom = BlockPos.ZERO;
        private boolean greenhouse;
        private long nextSip;
        private @Nullable VitalsPayload lastSent;

        /** Temperatura do ar, recalculada no intervalo da config ou quando o jogador se afasta. */
        double outdoors(ServerPlayer player) {
            long now = player.level().getGameTime();
            BlockPos pos = player.blockPosition();
            if (this.sampledAt == Long.MIN_VALUE || now - this.sampledAt >= ServerConfig.INSTANCE.climate.updateIntervalTicks.getAsInt()
                    || pos.distSqr(this.sampledFrom) > STALE_DISTANCE_SQR) {
                this.air = Climate.airTemperature(player.level(), pos);
                this.sampledAt = now;
                this.sampledFrom = pos;
            }
            return this.air;
        }

        void sync(ServerPlayer player, VitalsPayload payload) {
            if (!payload.equals(this.lastSent) && player.connection.hasChannel(VitalsPayload.TYPE)) {
                this.lastSent = payload;
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
    }
}
