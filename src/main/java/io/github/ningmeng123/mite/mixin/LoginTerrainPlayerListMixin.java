package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.mojang.authlib.GameProfile;
import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.survival.LoginTerrain;
import java.net.SocketAddress;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.attachment.AttachmentSync;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Split the 1.21.1 login after protocol setup and before publishing the player. @author NingMeng123 */
@Mixin(PlayerList.class)
public abstract class LoginTerrainPlayerListMixin {
    @Shadow @Final private MinecraftServer server;
    @Shadow @Final private List<ServerPlayer> players;
    @Shadow @Final private Map<UUID, ServerPlayer> playersByUUID;
    @Shadow @Final private Map<UUID, ServerStatsCounter> stats;
    @Shadow @Final private Map<UUID, PlayerAdvancements> advancements;

    @Inject(method = "placeNewPlayer", at = @At("HEAD"))
    private void mite$identifyNetworkLogin(Connection connection, ServerPlayer player, CommonListenerCookie cookie,
            CallbackInfo ci, @Share("networkLogin") LocalBooleanRef networkLogin) {
        // Direct placement by server-side tools has no client driving a terrain handshake.
        networkLogin.set(connection.getPacketListener() instanceof ServerConfigurationPacketListenerImpl);
    }

    @Inject(method = "canPlayerLogin", at = @At("RETURN"), cancellable = true)
    private void mite$reserveJoiningSlots(SocketAddress address, GameProfile profile, CallbackInfoReturnable<Component> cir) {
        if (cir.getReturnValue() != null) return;
        var list = (PlayerList)(Object)this;
        var reason = LoginTerrain.checkReservation(server, profile.getId(), list.getMaxPlayers() - players.size(),
                list.canBypassPlayerLimit(profile));
        if (reason != null) cir.setReturnValue(reason);
    }

    @Inject(method = "placeNewPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"),
            cancellable = true)
    private void mite$prepareLanding(Connection connection, ServerPlayer player, CommonListenerCookie cookie, CallbackInfo ci,
            @Local Optional<CompoundTag> saved, @Local MutableComponent message,
            @Share("networkLogin") LocalBooleanRef networkLogin) {
        if (!networkLogin.get()) return;
        LoginTerrain.begin(player, () -> mite$finishLogin(player, cookie, message, saved), () -> {
            player.getAdvancements().stopListening();
            advancements.remove(player.getUUID(), player.getAdvancements());
            stats.remove(player.getUUID(), player.getStats());
        });
        ci.cancel();
    }

    @Unique
    private void mite$finishLogin(ServerPlayer player, CommonListenerCookie cookie, Component message, Optional<CompoundTag> saved) {
        var list = (PlayerList)(Object)this;
        var level = player.serverLevel();
        list.broadcastSystemMessage(message, false);
        var status = server.getStatus();
        if (status != null && !cookie.transferred()) player.sendServerStatus(status);
        player.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(players));
        players.add(player);
        playersByUUID.put(player.getUUID(), player);
        server.invalidateStatus();
        list.broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(player)));
        level.addNewPlayer(player);
        server.getCustomBossEvents().onPlayerConnect(player);
        list.sendActivePlayerEffects(player);
        saved.filter(tag -> tag.contains("RootVehicle", 10)).ifPresent(tag -> mite$restoreVehicle(player, tag.getCompound("RootVehicle")));
        player.initInventoryMenu();
        AttachmentSync.syncInitialPlayerAttachments(player);
        EventHooks.firePlayerLoggedIn(player);
    }

    @Unique
    private static void mite$restoreVehicle(ServerPlayer player, CompoundTag saved) {
        var level = player.serverLevel();
        Entity root = EntityType.loadEntityRecursive(saved.getCompound("Entity"), level, entity -> level.addWithUUID(entity) ? entity : null);
        if (root == null) return;
        if (saved.hasUUID("Attach")) {
            UUID seat = saved.getUUID("Attach");
            root.getSelfAndPassengers().filter(entity -> seat.equals(entity.getUUID())).findFirst()
                    .ifPresent(entity -> player.startRiding(entity, true));
        }
        if (!player.isPassenger()) {
            Mite.LOGGER.warn("Could not restore login vehicle for {}", player.getGameProfile().getName());
            root.getSelfAndPassengers().toList().forEach(Entity::discard);
        }
    }
}
