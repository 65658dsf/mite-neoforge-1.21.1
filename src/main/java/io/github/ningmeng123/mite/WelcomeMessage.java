package io.github.ningmeng123.mite;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID)
public final class WelcomeMessage {
    private WelcomeMessage() {}

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        var mods = ModList.get();
        var mite = mods.getModContainerById(Mite.MOD_ID).orElseThrow().getModInfo();
        var welcome = Component.translatable("message.mite.welcome.version", mite.getVersion().toString());
        mods.getModContainerById("modern_ite").ifPresent(ite -> welcome.append(Component.translatable(
                "message.mite.welcome.ite_version", ite.getModInfo().getVersion().toString())));
        player.sendSystemMessage(welcome);
        player.sendSystemMessage(Component.translatable("message.mite.welcome.modpacks"));
        player.sendSystemMessage(profile("message.mite.welcome.github", "https://github.com/65658dsf"));
        player.sendSystemMessage(profile("message.mite.welcome.bilibili", "https://space.bilibili.com/500351788"));
        player.sendSystemMessage(profile("message.mite.welcome.curseforge", "https://www.curseforge.com/members/65658dsf/projects"));
    }

    private static Component profile(String key, String url) {
        var link = Component.literal(url).withStyle(style -> style.withColor(ChatFormatting.AQUA)
                .withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url)));
        return Component.translatable(key, link);
    }
}
