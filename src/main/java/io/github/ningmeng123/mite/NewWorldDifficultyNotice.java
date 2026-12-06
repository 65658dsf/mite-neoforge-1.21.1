package io.github.ningmeng123.mite;

import io.github.ningmeng123.mite.config.MiteConfig;
import io.github.ningmeng123.mite.network.NewWorldDifficultyPayload;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Keep the notice for the first player, including on a server restarted before its first login. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID)
public final class NewWorldDifficultyNotice extends SavedData {
    private static final String FILE = "mite_new_world_difficulty";
    private static final Factory<NewWorldDifficultyNotice> FACTORY =
            new Factory<>(NewWorldDifficultyNotice::new, NewWorldDifficultyNotice::load);
    private boolean pending;

    @SubscribeEvent
    public static void worldLoaded(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD
                && !level.getServer().getWorldData().overworldData().isInitialized()
                && MiteConfig.usesDefaultGameplaySettings()) {
            var notice = level.getDataStorage().computeIfAbsent(FACTORY, FILE);
            notice.pending = true;
            notice.setDirty();
        }
    }

    @SubscribeEvent
    public static void playerJoined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer || player.connection == null) return;
        var notice = player.server.overworld().getDataStorage().get(FACTORY, FILE);
        if (notice == null || !notice.pending) return;
        if (MiteConfig.usesDefaultGameplaySettings() && player.connection.hasChannel(NewWorldDifficultyPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new NewWorldDifficultyPayload());
        }
        notice.pending = false;
        notice.setDirty();
    }

    private static NewWorldDifficultyNotice load(CompoundTag tag, HolderLookup.Provider registries) {
        var notice = new NewWorldDifficultyNotice();
        notice.pending = tag.getBoolean("pending");
        return notice;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("pending", pending);
        return tag;
    }
}
