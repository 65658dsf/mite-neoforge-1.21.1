package io.github.ningmeng123.mite.client;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import io.github.ningmeng123.mite.Mite;
import java.util.EnumMap;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLConfig;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** Check installed mods in the background when joining a world. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID, value = Dist.CLIENT)
public final class UpdateNotification {
    private static final Cache<CurseForgeProject, CompletableFuture<Optional<CurseForgeProject.Release>>> checks =
            CacheBuilder.newBuilder().expireAfterWrite(1, TimeUnit.HOURS).build();
    private static final EnumMap<CurseForgeProject, String> announced = new EnumMap<>(CurseForgeProject.class);

    private UpdateNotification() {}

    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        if (!FMLConfig.getBoolConfigValue(FMLConfig.ConfigValue.VERSION_CHECK)) return;
        var client = Minecraft.getInstance();
        var connection = event.getConnection();
        for (var project : CurseForgeProject.values()) {
            var container = ModList.get().getModContainerById(project.modId);
            if (container.isEmpty()) continue;
            var info = container.get().getModInfo();
            String installed = info.getVersion().toString();
            var check = checks.asMap().computeIfAbsent(project, key -> key.check(installed).exceptionally(error -> {
                Mite.LOGGER.debug("Could not check CurseForge for {} updates", key.modId, error);
                return Optional.empty();
            }));
            check.thenAcceptAsync(update -> update.ifPresent(release -> {
                if (client.getConnection() == null || client.getConnection().getConnection() != connection
                        || release.version().equals(announced.get(project))) return;
                var link = Component.translatable("message.mite.update.view").withStyle(style -> style
                        .withColor(ChatFormatting.AQUA).withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, release.url())));
                client.gui.getChat().addMessage(Component.translatable("message.mite.update.available",
                        info.getDisplayName(), installed, release.version(), link));
                announced.put(project, release.version());
            }), client);
        }
    }

}
