package com.terracore.ecology;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.wolf.Wolf;

/** No inverno rigoroso, a matilha persegue também presas grandes. Rebanhos criados pelo jogador ficam de fora. */
final class WinterHuntGoal extends NearestAttackableTargetGoal<Animal> {
    /** Entre duas oportunidades; {@link WolfPack#takesAction} aproveita uma em cada cinco no padrão. */
    private static final int CHECK_INTERVAL = 40;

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
        // O sorteio vem antes da busca por presas, que é a parte cara.
        return WolfPack.takesAction(this.wolf) && super.canUse() && WolfPack.canHunt(this.wolf);
    }

    @Override
    public boolean canContinueToUse() {
        return !this.wolf.isTame() && super.canContinueToUse();
    }
}
