package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import java.util.function.Supplier;
import net.minecraft.SystemReport;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

/** Omit the seed from local diagnostic reports when cheats are off. @author NingMeng123 */
@Mixin(MinecraftServer.class)
public abstract class WorldSeedReportMixin {
    @WrapWithCondition(method = "fillSystemReport",
            slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=World Seed")),
            at = @At(value = "INVOKE", ordinal = 0,
                    target = "Lnet/minecraft/SystemReport;setDetail(Ljava/lang/String;Ljava/util/function/Supplier;)V"))
    private boolean mite$includeWorldSeed(SystemReport report, String key, Supplier<String> value) {
        MinecraftServer server = (MinecraftServer) (Object) this;
        return server.isDedicatedServer() || server.getWorldData().isAllowCommands()
                || (server.getPlayerList() != null && server.getPlayerList().isAllowCommandsForAllPlayers());
    }
}
