package org.raspizdai.saraycore.net;

import org.raspizdai.saraycore.SarayCore;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Common-side registration for payloads that are handled on the client.
 *
 * <p>NeoForge registers payload codecs on the side that runs the registration,
 * and the <em>sending</em> side needs the codec to encode. A player-bound
 * payload therefore has to be registered on the server as well, which a
 * {@code value = Dist.CLIENT} subscriber cannot do. Registering it here (both
 * sides) keeps dedicated servers able to send it; the handler itself only ever
 * runs on clients and touches common state only, so this class stays loadable
 * on a dedicated server.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class SarayCorePayloads {

    private SarayCorePayloads() {
    }

    @SubscribeEvent
    public static void onRegisterPayloadHandlers(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                SarayCorePackets.ServerTps.TYPE,
                SarayCorePackets.ServerTps.STREAM_CODEC,
                SarayCorePayloads::handleServerTps);
    }

    private static void handleServerTps(SarayCorePackets.ServerTps payload, IPayloadContext context) {
        TpsSample.set(payload.tps());
    }
}