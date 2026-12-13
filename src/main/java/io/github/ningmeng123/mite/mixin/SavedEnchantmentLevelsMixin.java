package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.Codec;
import io.github.ningmeng123.mite.enchantment.EnchantmentLevelRules;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Both compact and full enchantment components decode through LEVELS_CODEC. @author NingMeng123 */
@Mixin(ItemEnchantments.class)
public abstract class SavedEnchantmentLevelsMixin {
    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lcom/mojang/serialization/codecs/UnboundedMapCodec;xmap(Ljava/util/function/Function;Ljava/util/function/Function;)Lcom/mojang/serialization/Codec;"))
    private static <A> Codec<A> mite$migrateLevels(Codec<A> original) {
        return EnchantmentLevelRules.migrateLevels(original);
    }
}
