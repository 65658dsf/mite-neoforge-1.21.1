package io.github.ningmeng123.mite.network;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.combat.SpearCombat;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The client signals an attack, including a miss. The server chooses all targets. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public record SpearJabPayload() implements CustomPacketPayload {
    public static final SpearJabPayload INSTANCE = new SpearJabPayload();
    private static final Type<SpearJabPayload> TYPE = new Type<>(ResourceLocation.parse("mite:spear_jab"));
    @Override public Type<SpearJabPayload> type() { return TYPE; }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, StreamCodec.<RegistryFriendlyByteBuf, SpearJabPayload>unit(INSTANCE),
                (request, context) -> {
                    if (context.player() instanceof ServerPlayer player) SpearCombat.jab(player);
                });
    }
}
