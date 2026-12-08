package io.github.ningmeng123.mite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.ningmeng123.mite.item.SpearItem;
import io.github.ningmeng123.mite.item.SpearMaterial;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/** Drives the grip and arm from the same kinetic windows as the server. @author NingMeng123 */
public final class SpearAnimations implements IClientItemExtensions {
    private static float progress(float value, float start, float end) {
        return Mth.clamp((value - start) / (end - start), 0F, 1F);
    }

    private static float ease(float t) {
        return t * t * (3F - 2F * t);
    }

    private record Charge(float raise, float turn, float tired, float lower, float rest, float slow, float fast) {
        static Charge at(SpearMaterial material, float ticks) {
            float raise = progress(ticks, 0, material.windup);
            float active = ticks - material.windup;
            float tired = ease(progress(active, material.dismountTicks - 20, material.dismountTicks));
            float lower = ease(progress(active, material.knockbackTicks - 20, material.knockbackTicks + 20));
            float rest = ease(progress(active, material.damageTicks - 5, material.damageTicks));
            float shake = 2F * tired * (1F - rest);
            return new Charge(raise, ease(progress(raise, .50F, .55F)), tired, lower, rest,
                    shake * Mth.sin(ticks * 19F * Mth.DEG_TO_RAD), shake * Mth.sin(ticks * 30F * Mth.DEG_TO_RAD));
        }
    }

    private static boolean braced(LivingEntity owner, HumanoidArm arm, ItemStack rendered) {
        // The first-person renderer caches its stack independently of equipment and durability updates.
        return owner.isUsingItem() && arm == owner.getMainArm() && owner.getUsedItemHand() == InteractionHand.MAIN_HAND
                && ItemStack.isSameItem(owner.getUseItem(), rendered);
    }

    private static float jab(float swing) {
        return ease(progress(swing, 0F, .2F)) - ease(progress(swing, .4F, 1F));
    }

    @Override public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm,
            ItemStack stack, float partial, float equip, float swing) {
        if (arm != player.getMainArm()) return false;
        boolean using = braced(player, arm, stack);
        if (!using && swing <= 0) return false;
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(side * .56F, -.52F - .6F * equip, -.72F);
        if (using) {
            var p = Charge.at(((SpearItem) stack.getItem()).material, player.getTicksUsingItem() + partial);
            float start = progress(p.raise, 0, .5F);
            float middle = progress(p.raise, .5F, .8F);
            float end = progress(p.raise, .8F, 1F);
            pose.translate(side * (.15F * p.raise - .05F * end - .1F * p.tired + .005F * p.slow),
                    .075F * (middle - p.raise) + .01F * p.fast, .05F * (start - end) + .005F * p.slow);
            pose.rotateAround(Axis.XP.rotationDegrees(-65F * ease(p.raise) - 35F * p.lower + 100F * p.rest - .5F * p.fast), 0, .1F, 0);
            pose.rotateAround(Axis.YP.rotationDegrees(side * (90F * (p.turn - p.tired) - 2F * p.slow)), side * .15F, 0, 0);
        } else {
            float thrust = jab(swing);
            pose.translate(0, -.06F * thrust, -.4F * thrust);
            pose.mulPose(Axis.XP.rotationDegrees(-70F * thrust));
        }
        return true;
    }

    public static void poseArm(HumanoidModel<?> model, LivingEntity owner, float age) {
        var stack = owner.getMainHandItem();
        if (!(stack.getItem() instanceof SpearItem spear)) return;
        var hand = owner.getMainArm();
        var arm = hand == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        int side = hand == HumanoidArm.RIGHT ? 1 : -1;
        float partial = Mth.clamp(age - owner.tickCount, 0F, 1F);
        float pitch = -.77F + model.head.xRot;
        if (owner.isFallFlying() || owner.getSwimAmount(partial) > 0F) pitch -= .96F;
        arm.xRot = Mth.clamp(pitch, -120F * Mth.DEG_TO_RAD, 30F * Mth.DEG_TO_RAD);
        arm.yRot = Mth.clamp(model.head.yRot - .1F * side, -Mth.PI / 3F, Mth.PI / 3F);
        arm.zRot = 0;
        if (braced(owner, hand, stack)) {
            var p = Charge.at(spear.material, owner.getTicksUsingItem() + partial);
            arm.xRot += Mth.DEG_TO_RAD * (-40F * progress(p.raise, 0, .5F) + 30F * progress(p.raise, .5F, .8F)
                    - 20F * progress(p.raise, .8F, 1F) + 20F * p.lower + 10F * p.rest + 1.2F * p.slow);
            arm.yRot -= side * Mth.DEG_TO_RAD * p.fast;
            arm.zRot = -side * Mth.DEG_TO_RAD * p.slow;
        } else if (owner.swinging && owner.swingingArm == InteractionHand.MAIN_HAND) {
            arm.xRot -= .7F * jab(owner.getAttackAnim(partial));
        }
    }

    public static void poseHeldItem(PoseStack pose, LivingEntity owner, ItemStack stack, HumanoidArm arm, float partial) {
        if (!(stack.getItem() instanceof SpearItem spear) || !braced(owner, arm, stack)) return;
        var p = Charge.at(spear.material, owner.getTicksUsingItem() + partial);
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float forward = p.raise - p.rest;
        pose.translate(0, 0, -.38F * forward);
        pose.rotateAround(Axis.XN.rotationDegrees(70F * forward), 0, -.03125F, .125F);
        pose.rotateAround(Axis.YP.rotationDegrees(side * 90F * (p.raise - p.tired)), 0, 0, .125F);
    }
}
