package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.entity.R196Silverfish;
import io.github.ningmeng123.mite.entity.R196Spider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

/** R196 on.bl uses movement speed for forward input and of.bg supplies fixed ground acceleration. @author NingMeng123 */
@Mixin({Spider.class, Silverfish.class})
public abstract class SourceArthropodMovementMixin extends Monster {
    protected SourceArthropodMovementMixin(EntityType<? extends Monster> type, Level level) { super(type, level); }

    @Override public void setSpeed(float input) {
        var type = getType();
        if (type == EntityType.SILVERFISH || type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER
                || (Object)this instanceof R196Silverfish || (Object)this instanceof R196Spider) {
            // Modern Mob.setSpeed writes both fields. Restore the controller input after setting acceleration.
            super.setSpeed(input == 0F ? 0F : .1F);
            setZza(input);
        } else super.setSpeed(input);
    }
}
