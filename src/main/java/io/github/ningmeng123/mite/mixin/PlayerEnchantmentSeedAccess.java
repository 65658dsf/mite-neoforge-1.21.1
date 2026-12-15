package io.github.ningmeng123.mite.mixin;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Change only the saved offer seed, without firing an enchantment or XP event. @author NingMeng123 */
@Mixin(Player.class)
public interface PlayerEnchantmentSeedAccess {
    @Accessor("enchantmentSeed")
    void mite$setEnchantmentSeed(int seed);
}
