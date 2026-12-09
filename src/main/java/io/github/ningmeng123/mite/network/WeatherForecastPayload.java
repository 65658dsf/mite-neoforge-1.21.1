package io.github.ningmeng123.mite.network;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.rules.WeatherForecast;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Send the forecast without disclosing the server's world seed. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public record WeatherForecastPayload(WeatherForecast forecast, boolean clockRunning) implements CustomPacketPayload {
    private static final Type<WeatherForecastPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "weather_forecast"));
    private static final StreamCodec<RegistryFriendlyByteBuf, WeatherForecastPayload> CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeVarLong(packet.forecast.rainEnd());
                buf.writeVarLong(packet.forecast.thunderEnd());
                buf.writeEnum(packet.forecast.tomorrow());
                buf.writeBoolean(packet.clockRunning);
            }, buf -> new WeatherForecastPayload(new WeatherForecast(buf.readVarLong(), buf.readVarLong(),
                    buf.readEnum(WeatherForecast.Outlook.class)), buf.readBoolean()));

    private static final Map<ServerPlayer, WeatherForecastPayload> SENT = new WeakHashMap<>();
    private static WeatherForecastPayload latest;

    @Override public Type<WeatherForecastPayload> type() { return TYPE; }
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (packet, context) -> context.enqueueWork(() -> latest = packet));
    }
    public void sendIfChanged(ServerPlayer player) {
        if (player.connection == null || !player.connection.hasChannel(TYPE) || equals(SENT.get(player))) return;
        PacketDistributor.sendToPlayer(player, this);
        SENT.put(player, this);
    }
    public static WeatherForecastPayload latest() { return latest; }
    public static void clearClientState() { latest = null; }
}
