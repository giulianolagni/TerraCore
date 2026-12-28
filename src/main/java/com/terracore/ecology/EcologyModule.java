package com.terracore.ecology;

import com.terracore.TerraCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Liga o módulo de ecologia ao jogo: caça, comportamento da fauna e plantas silvestres. */
public final class EcologyModule {
    /** Animais que se abrigam de tempestades. Só funciona com os que usam objetivos ({@code Goal}), e não {@code Brain}. */
    public static final TagKey<EntityType<?>> SEEKS_SHELTER = tag("seeks_shelter");
    /** Presas grandes, que os lobos só enfrentam em matilha e no inverno. */
    public static final TagKey<EntityType<?>> WINTER_PREY = tag("winter_prey");

    /** Animais de sangue frio, mortos-vivos e criaturas de fogo, que não soltam vapor ao respirar no frio. */
    public static final TagKey<EntityType<?>> NO_BREATH_VAPOR = tag("no_breath_vapor");

    /** Biomas onde se ouvem cigarras e grilos no verão, e pássaros na primavera. */
    public static final TagKey<Biome> CHIRPING_INSECTS = TagKey.create(Registries.BIOME, TerraCore.id("ambience/insects"));
    public static final TagKey<Biome> SONGBIRDS = TagKey.create(Registries.BIOME, TerraCore.id("ambience/birds"));
    /** Biomas com vaga-lumes nas noites quentes de verão. */
    public static final TagKey<Biome> FIREFLIES = TagKey.create(Registries.BIOME, TerraCore.id("ambience/fireflies"));

    /** Neve e lama em que o cliente desenha pegadas. */
    public static final TagKey<Block> SNOWY_PRINTS = TagKey.create(Registries.BLOCK, TerraCore.id("footprints/snow"));
    public static final TagKey<Block> MUDDY_PRINTS = TagKey.create(Registries.BLOCK, TerraCore.id("footprints/mud"));

    /** Antes do passeio e depois de fugir, acasalar e seguir comida, na escala usada pelos animais do jogo. */
    private static final int SHELTER_PRIORITY = 5;
    private static final int PACK_PRIORITY = 7;
    private static final int TERRITORY_PRIORITY = 4;
    private static final int HUNT_PRIORITY = 5;

    private EcologyModule() {
    }

    private static TagKey<EntityType<?>> tag(String path) {
        return TagKey.create(Registries.ENTITY_TYPE, TerraCore.id(path));
    }

    public static void register(IEventBus modBus) {
        FloraContent.register(modBus);
        NeoForge.EVENT_BUS.addListener(Wildlife::onDeath);
        NeoForge.EVENT_BUS.addListener(Wildlife::onSpawnCheck);
        NeoForge.EVENT_BUS.addListener(WildRegrowth::onServerTick);
        NeoForge.EVENT_BUS.addListener(WildRegrowth::onServerStopped);
        NeoForge.EVENT_BUS.addListener(EcologyModule::onLevelTick);
        NeoForge.EVENT_BUS.addListener(EcologyModule::onJoinLevel);
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.tickRateManager().runsNormally() && level.getServer().overworld() != null) {
            Wildlife.tick(level);
        }
    }

    /** Os objetivos leem a config e a estação a cada uso, então mudar qualquer uma vale também para quem já existe. */
    private static void onJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (event.getEntity() instanceof PathfinderMob animal && animal.is(SEEKS_SHELTER)) {
            animal.goalSelector.addGoal(SHELTER_PRIORITY, new SeekShelterGoal(animal));
        }
        if (event.getEntity() instanceof Wolf wolf) {
            wolf.goalSelector.addGoal(PACK_PRIORITY, new FollowPackGoal(wolf));
            wolf.targetSelector.addGoal(TERRITORY_PRIORITY, new DefendTerritoryGoal(wolf));
            wolf.targetSelector.addGoal(HUNT_PRIORITY, new WinterHuntGoal(wolf));
        }
    }
}
