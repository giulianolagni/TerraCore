package com.terraviva.ecology;

import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Matilha defendendo território em um inverno rigoroso. Ela primeiro rosna e encara; só ataca quem continua perto depois
 * do aviso, e desiste de quem se afasta. Um osso na mão acalma a matilha, então ainda dá para domesticar no inverno.
 */
final class DefendTerritoryGoal extends Goal {
    static final double TERRITORY = 8;
    /** Distância em que a matilha desiste. Maior que o território, para que ela não hesite na borda. */
    static final double PURSUIT = 16;
    static final int WARNING_TICKS = 70;

    /** Entre duas oportunidades; {@link WolfPack#takesAction} aproveita uma em cada cinco no padrão. */
    private static final int CHECK_INTERVAL = 4;
    private static final int GROWL_INTERVAL = 25;
    private static final int COOLDOWN_TICKS = 200;
    private static final long NOT_ANGRY = -1;

    private final Wolf wolf;
    private final TargetingConditions intruders = TargetingConditions.forCombat().range(TERRITORY)
            .selector((target, level) -> !target.isHolding(Items.BONE));
    private @Nullable LivingEntity intruder;
    private int warnedFor;
    private long restUntil;

    DefendTerritoryGoal(Wolf wolf) {
        this.wolf = wolf;
        this.setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        ServerLevel level = getServerLevel(this.wolf);
        if (this.wolf.getRandom().nextInt(reducedTickDelay(CHECK_INTERVAL)) != 0 || level.getGameTime() < this.restUntil
                || !WolfPack.takesAction(this.wolf)) {
            return false;
        }
        this.intruder = level.getNearestPlayer(this.intruders, this.wolf);
        return this.intruder != null && WolfPack.canHunt(this.wolf);
    }

    @Override
    public boolean canContinueToUse() {
        if (this.intruder == null || !this.intruder.isAlive() || !this.wolf.canAttack(this.intruder) || this.wolf.isTame()) {
            return false;
        }
        double limit = this.isWarning() ? TERRITORY : PURSUIT;
        return this.wolf.distanceToSqr(this.intruder) <= limit * limit;
    }

    private boolean isWarning() {
        return this.warnedFor < WARNING_TICKS;
    }

    @Override
    public void start() {
        this.warnedFor = 0;
        // Com raiva e sem alvo, o lobo fica de olhos vermelhos e rosna: é o aviso que o jogador vê.
        this.wolf.startPersistentAngerTimer();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (this.intruder == null) {
            return;
        }
        if (this.isWarning()) {
            if (this.warnedFor % GROWL_INTERVAL == 0) {
                this.wolf.playAmbientSound();
            }
            this.wolf.getNavigation().stop();
            this.wolf.getLookControl().setLookAt(this.intruder, 30, 30);
            this.warnedFor++;
        } else if (this.wolf.getTarget() != this.intruder) {
            this.wolf.setTarget(this.intruder);
        }
    }

    @Override
    public void stop() {
        // Não usa stopBeingAngry, que esqueceria quem acabou de ferir o lobo e impediria a defesa normal.
        this.wolf.setTarget(null);
        this.wolf.setPersistentAngerTarget(null);
        this.wolf.setPersistentAngerEndTime(NOT_ANGRY);
        if (!this.isWarning()) {
            this.restUntil = getServerLevel(this.wolf).getGameTime() + COOLDOWN_TICKS;
        }
        this.intruder = null;
    }
}
