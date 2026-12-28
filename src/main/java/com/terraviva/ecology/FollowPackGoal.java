package com.terraviva.ecology;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.wolf.Wolf;

/** No inverno rigoroso, mantém os lobos perto do líder em vez de vagarem sozinhos. */
final class FollowPackGoal extends Goal {
    private static final double TOO_FAR = 8;
    private static final double CLOSE_ENOUGH = 4;
    private static final int CHECK_INTERVAL = 40;
    private static final int REPATH_TICKS = 10;

    private final Wolf wolf;
    private Wolf leader;
    private int ticksToRepath;

    FollowPackGoal(Wolf wolf) {
        this.wolf = wolf;
        this.leader = wolf;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (this.wolf.getRandom().nextInt(reducedTickDelay(CHECK_INTERVAL)) != 0 || WolfPack.activity(this.wolf) <= 0) {
            return false;
        }
        this.leader = WolfPack.leader(this.wolf);
        return this.wolf.distanceToSqr(this.leader) > TOO_FAR * TOO_FAR;
    }

    @Override
    public boolean canContinueToUse() {
        return this.leader.isAlive() && !this.leader.isTame() && !this.wolf.isTame() && !this.wolf.getNavigation().isDone()
                && this.wolf.distanceToSqr(this.leader) > CLOSE_ENOUGH * CLOSE_ENOUGH;
    }

    @Override
    public void start() {
        this.ticksToRepath = 0;
        this.wolf.getNavigation().moveTo(this.leader, 1);
    }

    @Override
    public void tick() {
        if (--this.ticksToRepath <= 0) {
            this.ticksToRepath = this.adjustedTickDelay(REPATH_TICKS);
            this.wolf.getNavigation().moveTo(this.leader, 1);
        }
    }

    @Override
    public void stop() {
        this.wolf.getNavigation().stop();
        this.leader = this.wolf;
    }
}
