package com.terracore.client;

import com.terracore.config.ClientConfig;
import com.terracore.config.section.LensConfig;
import com.terracore.lens.HarvestTool;
import com.terracore.lens.LensDataPayload;
import com.terracore.lens.LensRequestPayload;
import com.terracore.lens.LensTarget;
import com.terracore.lens.RedstoneReading;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.CustomizeHudOverlayEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/** TerraLens: mostra o que está na mira e pede ao servidor o que o cliente não sabe. */
final class LensHud {
    /** Intervalo entre os pedidos enquanto o jogador olha para o mesmo lugar. */
    private static final int REFRESH_TICKS = 10;
    /** Intervalo mínimo ao trocar de alvo, para varrer o cenário com a mira não gerar um pacote por tick. */
    private static final int MIN_INTERVAL_TICKS = 3;
    private static final double BREAK_STAGES = 10;

    private static @Nullable LensTarget target;
    private static @Nullable LensTarget requested;
    private static long requestedAt;
    private static @Nullable LensDataPayload answer;
    /** Onde acabam as barras de chefe desenhadas neste quadro. */
    private static int bossBarsBottom;

    private LensHud() {
    }

    static void clear() {
        target = null;
        requested = null;
        answer = null;
    }

    private static boolean isEnabled() {
        LensConfig config = ClientConfig.INSTANCE.lens;
        return config.isEnabled() && !OtherMods.replaces(OtherMods.INSPECTORS, config.disableWithJade.getAsBoolean());
    }

    static void tick(Minecraft minecraft) {
        while (TerraCoreKeys.TOGGLE_LENS.consumeClick()) {
            toggle(minecraft);
        }
        target = isEnabled() ? find(minecraft) : null;
        if (target == null || minecraft.level == null || !ClientConfig.INSTANCE.lens.showTelemetry.getAsBoolean()) {
            requested = null;
            return;
        }
        long now = minecraft.level.getGameTime();
        long waited = Math.abs(now - requestedAt);
        if (waited >= (target.equals(requested) ? REFRESH_TICKS : MIN_INTERVAL_TICKS)) {
            requested = target;
            requestedAt = now;
            ClientPacketDistributor.sendToServer(new LensRequestPayload(target));
        }
    }

    private static void toggle(Minecraft minecraft) {
        if (OtherMods.replaces(OtherMods.INSPECTORS, ClientConfig.INSTANCE.lens.disableWithJade.getAsBoolean())) {
            notify(minecraft, Component.translatable("terracore.lens.replaced"));
            return;
        }
        boolean enabled = !ClientConfig.INSTANCE.lens.isEnabled();
        ClientConfig.INSTANCE.lens.enabled.set(enabled);
        ClientConfig.INSTANCE.lens.enabled.save();
        notify(minecraft, Component.translatable(enabled ? "terracore.lens.enabled" : "terracore.lens.disabled"));
    }

    private static void notify(Minecraft minecraft, Component message) {
        if (minecraft.player != null) {
            minecraft.player.sendOverlayMessage(message);
        }
    }

    private static @Nullable LensTarget find(Minecraft minecraft) {
        @Nullable HitResult hit = minecraft.hitResult;
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
            return LensTarget.of(block.getBlockPos());
        }
        return hit instanceof EntityHitResult entity && ClientConfig.INSTANCE.lens.showEntities.getAsBoolean() ? LensTarget.of(entity.getEntity()) : null;
    }

    static void receive(LensDataPayload payload) {
        answer = payload;
    }

    static void onBossBar(CustomizeHudOverlayEvent.BossEventProgress event) {
        bossBarsBottom = Math.max(bossBarsBottom, event.getY() + event.getIncrement());
    }

    static void render(GuiGraphicsExtractor graphics) {
        int reserved = bossBarsBottom;
        bossBarsBottom = 0;
        Minecraft minecraft = Minecraft.getInstance();
        @Nullable LocalPlayer player = minecraft.player;
        if (target == null || player == null || minecraft.level == null || minecraft.gui.screen() != null || minecraft.gui.hud.isHidden()
                || minecraft.getDebugOverlay().showDebugScreen() || !isEnabled()) {
            return;
        }
        @Nullable LensPanel panel = switch (minecraft.hitResult) {
            case BlockHitResult hit when hit.getType() == HitResult.Type.BLOCK -> describe(minecraft, minecraft.level, player, hit.getBlockPos());
            case EntityHitResult hit when ClientConfig.INSTANCE.lens.showEntities.getAsBoolean() && !hit.getEntity().isInvisibleTo(player) ->
                    describe(minecraft, hit.getEntity());
            case null, default -> null;
        };
        if (panel != null) {
            LensConfig config = ClientConfig.INSTANCE.lens;
            panel.draw(graphics, config.positionX.getAsDouble(), config.positionY.getAsDouble(), (float) config.scale.getAsDouble(),
                    config.backgroundOpacity.getAsDouble(), reserved);
        }
    }

    private static @Nullable LensPanel describe(Minecraft minecraft, ClientLevel level, LocalPlayer player, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return null;
        }
        LensPanel panel = new LensPanel(minecraft.font, state.getCloneItemStack(pos, level, false, player));
        panel.add(state.getBlock().getName());
        if (ClientConfig.INSTANCE.lens.showTool.getAsBoolean()) {
            addTool(panel, level, player, pos, state);
        }
        addTelemetry(panel, LensTarget.of(pos));
        RedstoneReading.describe(level, pos, state).forEach(panel::add);
        addMod(panel, BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace());
        if (minecraft.gameMode != null && minecraft.gameMode.isDestroying()) {
            panel.setBreaking((minecraft.gameMode.getDestroyStage() + 1) / BREAK_STAGES);
        }
        return panel;
    }

    private static void addTool(LensPanel panel, ClientLevel level, LocalPlayer player, BlockPos pos, BlockState state) {
        if (state.getDestroySpeed(level, pos) < 0) {
            panel.add(Component.translatable("terracore.lens.unbreakable").withStyle(ChatFormatting.DARK_RED));
            return;
        }
        @Nullable Item tool = HarvestTool.recommended(state);
        boolean harvestable = player.hasCorrectToolForDrops(state, level, pos);
        ChatFormatting color = harvestable ? ChatFormatting.GREEN : ChatFormatting.RED;
        Component mark = harvestable ? Component.literal(" ✔") : Component.literal(" ✘");
        if (tool != null) {
            panel.add(Component.translatable("terracore.lens.tool", new ItemStack(tool).getHoverName()).append(mark).withStyle(color));
        } else if (!harvestable) {
            panel.add(Component.translatable("terracore.lens.not_harvestable").append(mark).withStyle(color));
        }
    }

    private static LensPanel describe(Minecraft minecraft, Entity entity) {
        @Nullable ItemStack picked = entity.getPickResult();
        LensPanel panel = new LensPanel(minecraft.font, picked == null ? ItemStack.EMPTY : picked);
        panel.add(entity.getDisplayName());
        if (entity instanceof LivingEntity living) {
            panel.add(Component.translatable("terracore.lens.health", number(living.getHealth()), number(living.getMaxHealth())));
            LensMath.Hearts hearts = LensMath.Hearts.of(living.getHealth(), living.getMaxHealth());
            if (hearts.fits()) {
                panel.addHearts(hearts);
            }
            if (living.getArmorValue() > 0) {
                panel.add(Component.translatable("terracore.lens.armor", living.getArmorValue()));
            }
        }
        addTelemetry(panel, LensTarget.of(entity));
        addMod(panel, BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace());
        return panel;
    }

    /** Uma casa decimal, só quando ela existe. */
    private static String number(float value) {
        return value == Math.rint(value) ? Integer.toString((int) value) : String.format(Locale.ROOT, "%.1f", value);
    }

    private static void addTelemetry(LensPanel panel, LensTarget looking) {
        if (answer != null && answer.target().equals(looking) && ClientConfig.INSTANCE.lens.showTelemetry.getAsBoolean()) {
            answer.lines().forEach(panel::add);
        }
    }

    private static void addMod(LensPanel panel, String modId) {
        panel.add(Component.translatable("terracore.guide.mod", OtherMods.nameOf(modId)).withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
    }
}
