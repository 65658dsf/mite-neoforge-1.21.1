package io.github.ningmeng123.mite.mixin.client;

import io.github.ningmeng123.mite.rules.R196VanillaMobRules;
import jeresources.entry.MobEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Distinguish genuinely empty species from an undiscovered table. @author NingMeng123 */
@Pseudo
@Mixin(targets = "jeresources.jei.mob.MobWrapper", remap = false)
public abstract class JerMobWrapperMixin {
    @Inject(method = "drawInfo(Ljeresources/entry/MobEntry;IILnet/minecraft/client/gui/GuiGraphics;DD)V", at = @At("TAIL"))
    private void mite$emptyLoot(MobEntry entry, int width, int height, GuiGraphics gui, double x, double y, CallbackInfo ci) {
        if (!entry.getDrops().isEmpty()) return;
        var type = entry.getEntity().getType();
        var ns = BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace();
        if (ns.equals("mite") || ns.equals("modern_ite") || R196VanillaMobRules.managed(type))
            gui.drawCenteredString(Minecraft.getInstance().font, Component.translatable("mite.jer.no_loot"), 131, 78, 0xFFFFFF);
    }
}
