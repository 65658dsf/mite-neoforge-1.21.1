package io.github.ningmeng123.mite.entity;

import javax.annotation.Nullable;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Desert skeleton archer. @author NingMeng123 */
public final class Parched extends AbstractSkeleton {
    public Parched(EntityType<? extends Parched> type, Level level) { super(type, level); }

    @Override protected boolean isSunBurnTick() { return false; }
    @Override protected int getHardAttackInterval() { return 50; }
    @Override protected int getAttackInterval() { return 70; }
    @Override protected SoundEvent getStepSound() { return SoundEvents.SKELETON_STEP; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SKELETON_AMBIENT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SKELETON_DEATH; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SKELETON_HURT; }

    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return !effect.is(MobEffects.WEAKNESS) && super.canBeAffected(effect);
    }

    @Override protected AbstractArrow getArrow(ItemStack ammo, float power, @Nullable ItemStack bow) {
        AbstractArrow projectile = super.getArrow(ammo, power, bow);
        if (projectile instanceof Arrow arrow) arrow.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600));
        return projectile;
    }
}
