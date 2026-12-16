package io.github.ningmeng123.mite.client.config;

import com.google.gson.Gson;
import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.api.MiteExtensions;
import io.github.ningmeng123.mite.config.GravelDropSettings;
import io.github.ningmeng123.mite.config.MiteConfig;
import io.github.ningmeng123.mite.config.MonsterArmorSettings;
import io.github.ningmeng123.mite.network.GameplayConfigEditPayload;
import io.github.ningmeng123.mite.rules.MonsterArmorRules;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.network.PacketDistributor;

/** NeoForge's extension point is also used by Mod Menu (NeoForge Edition). @author NingMeng123 */
public final class MiteConfigClient {
    private static final Gson GSON = new Gson();
    private record Pending(long deadline, Consumer<Component> completion) {}
    private static final Map<Integer, Pending> PENDING = new HashMap<>();
    private static Map<String, Object> gameplayValues = Map.of();
    private static Map<String, Object> spawningValues = Map.of();
    private static GravelDropSettings.Snapshot gravelDrops;
    private static MonsterArmorRules.Settings monsterArmor;
    private static int nextRequest;
    private MiteConfigClient() {}
    public static void register(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, MiteSettingsScreen::new);
    }
    public static boolean editable() {
        var mc = Minecraft.getInstance();
        return localEditable() || mc.player != null && mc.player.hasPermissions(2)
                && mc.getConnection().hasChannel(GameplayConfigEditPayload.TYPE);
    }
    public static boolean localEditable() {
        return !remoteServer();
    }
    public static boolean remoteServer() {
        var mc = Minecraft.getInstance();
        return mc.getConnection() != null && !mc.hasSingleplayerServer();
    }
    static boolean netherOreSettingsAvailable() {
        if (!remoteServer()) return true;
        var snapshot = MiteConfig.effectiveSnapshot();
        return snapshot != MiteConfig.localSnapshot() && !snapshot.netherOres().isEmpty();
    }
    public static Map<String, Object> gameplayValues() { return gameplayValues; }
    static boolean dungeonsAriseSettingsAvailable() {
        return MiteConfig.DUNGEONS_ARISE_LOOT_REDUCTION != null
                && (!remoteServer() || gameplayValues.containsKey(MiteConfig.DUNGEONS_ARISE_LOOT_PATH));
    }
    public static boolean blockNightVisionShaders() {
        return blockPack(MiteConfig.BLOCK_NIGHT_VISION_SHADERS_PATH, MiteConfig.blockNightVisionShaders());
    }

    public static boolean blockNightVisionResourcePacks() {
        return blockPack(MiteConfig.BLOCK_NIGHT_VISION_RESOURCE_PACKS_PATH, MiteConfig.blockNightVisionResourcePacks());
    }

    public static boolean blockXrayResourcePacks() {
        return blockPack(MiteConfig.BLOCK_XRAY_RESOURCE_PACKS_PATH, MiteConfig.blockXrayResourcePacks());
    }

    private static boolean blockPack(String path, boolean localValue) {
        return remoteServer() ? !Boolean.FALSE.equals(gameplayValues.get(path)) : localValue;
    }

    public static GravelDropSettings.Rates gravelDropRates() {
        if (!remoteServer()) return GravelDropSettings.localRates();
        return gravelDrops == null ? null : gravelDrops.rates();
    }
    public static MonsterArmorRules.Settings monsterArmorSettings() {
        return remoteServer() ? monsterArmor : MonsterArmorSettings.localSettings();
    }
    public static boolean gravelDropsUseWholeFlint() {
        if (!remoteServer()) return GravelDropSettings.wholeFlint();
        return gravelDrops != null && gravelDrops.wholeFlint();
    }
    public static Map<String, Object> spawningControlValues() {
        return remoteServer() && !spawningValues.isEmpty() ? spawningValues : MiteExtensions.policy().spawningControlValues();
    }
    /** Complete with null only after the server confirms a save; never write a remote draft locally. */
    public static void saveRemote(String section, Object values, Consumer<Component> completion) {
        if (!remoteServer() || !editable()) {
            completion.accept(Component.translatable("mite.config.remote.denied"));
            return;
        }
        int requestId = ++nextRequest;
        PENDING.put(requestId, new Pending(System.nanoTime() + 20_000_000_000L, completion));
        try {
            PacketDistributor.sendToServer(new GameplayConfigEditPayload(requestId, section, GSON.toJson(values)));
        } catch (RuntimeException exception) {
            PENDING.remove(requestId);
            completion.accept(Component.translatable("mite.config.remote.send_failed"));
        }
    }
    public static void receiveEditResult(int requestId, boolean success, String message) {
        var pending = PENDING.remove(requestId);
        if (pending != null) pending.completion().accept(success ? null
                : message.startsWith("mite.config.remote.") ? Component.translatable(message) : Component.literal(message));
    }
    public static void receive(MiteConfig.Snapshot snapshot) {
        receive(snapshot, Map.of(), Map.of(), null, null);
    }
    public static void receive(MiteConfig.Snapshot snapshot, Map<String, Object> general, Map<String, Object> spawning,
                               GravelDropSettings.Snapshot gravel) {
        receive(snapshot, general, spawning, gravel, null);
    }
    public static void receive(MiteConfig.Snapshot snapshot, Map<String, Object> general, Map<String, Object> spawning,
                               GravelDropSettings.Snapshot gravel, MonsterArmorRules.Settings armor) {
        // Integrated server and client share the same config values. Never shadow live edits with an old packet.
        var mc = Minecraft.getInstance();
        if (mc.getConnection() != null && !mc.hasSingleplayerServer()) {
            MiteConfig.receiveServerSnapshot(snapshot);
            gameplayValues = Map.copyOf(general);
            spawningValues = Map.copyOf(spawning);
            gravelDrops = gravel;
            monsterArmor = armor;
        }
    }
    @EventBusSubscriber(modid = Mite.MOD_ID, value = Dist.CLIENT)
    public static final class ConnectionEvents {
        private ConnectionEvents() {}
        @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
            long now = System.nanoTime();
            var expired = PENDING.entrySet().stream().filter(entry -> now >= entry.getValue().deadline()).toList();
            for (var entry : expired) {
                PENDING.remove(entry.getKey());
                entry.getValue().completion().accept(Component.translatable("mite.config.remote.timeout"));
            }
        }
        @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
            MiteConfig.clearServerSnapshot();
            gameplayValues = Map.of();
            spawningValues = Map.of();
            gravelDrops = null;
            monsterArmor = null;
            var pending = java.util.List.copyOf(PENDING.values());
            PENDING.clear();
            pending.forEach(request -> request.completion().accept(Component.translatable("mite.config.remote.disconnected")));
        }
    }
}
