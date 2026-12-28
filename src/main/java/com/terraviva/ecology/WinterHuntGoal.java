package com.terraviva.ecology;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.wolf.Wolf;

/** No inverno rigoroso, a matilha persegue também presas grandes. Rebanhos criados pelo jogador ficam de fora. */
final class WinterHuntGoal extends NearestAttackableTargetGoal<Animal> {
    private static final int CHECK_INTERVAL = 200;

    private final Wolf wolf;

    WinterHuntGoal(Wolf wolf) {
        super(wolf, Animal.class, CHECK_INTERVAL, true, false, (prey, level) -> isPrey(prey));
        this.wolf = wolf;
    }

    private static boolean isPrey(LivingEntity prey) {
        return prey.is(EcologyModule.WINTER_PREY) && Wildlife.isWild(prey);
    }

    @Override
    public boolean canUse() {
        return super.canUse() && this.wolf.getRandom().nextDouble() < WolfPack.activity(this.wolf) && WolfPack.canHunt(this.wolf);
    }

    @Override
    public boolean canContinueToUse() {
        return !this.wolf.isTame() && super.canContinueToUse();
    }
}
