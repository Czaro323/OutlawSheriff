package pl.outlawrp.sheriff.integrations;

import de.maxhenkel.voicechat.api.BukkitVoicechatService;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import pl.outlawrp.sheriff.OutlawSheriff;
import pl.outlawrp.sheriff.managers.JailManager;

public final class VoiceHook implements VoicechatPlugin {
    private final OutlawSheriff plugin;

    private VoiceHook(OutlawSheriff plugin) { this.plugin = plugin; }

    static void register(OutlawSheriff plugin) {
        BukkitVoicechatService service = plugin.getServer().getServicesManager().load(BukkitVoicechatService.class);
        if (service != null) service.registerPlugin(new VoiceHook(plugin));
    }

    @Override
    public String getPluginId() { return "outlawsheriff"; }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(MicrophonePacketEvent.class, this::onMicrophone);
    }

    // wątek voice chatu - tylko dane z voiceCache
    private void onMicrophone(MicrophonePacketEvent event) {
        VoicechatConnection sender = event.getSenderConnection();
        if (sender == null) return;
        var id = sender.getPlayer().getUuid();
        JailManager.Pos from = plugin.jail().voiceCache.get(id);
        if (from == null || !from.jailed()) return;
        double range = plugin.getConfig().getDouble("voicechat.jail-distance", 2.0);
        event.cancel();
        VoicechatServerApi api = event.getVoicechat();
        var packet = event.getPacket().entitySoundPacketBuilder().entityUuid(id).distance((float) range).build();
        plugin.jail().voiceCache.forEach((other, to) -> {
            double dx = to.x() - from.x(), dy = to.y() - from.y(), dz = to.z() - from.z();
            if (other.equals(id) || !to.world().equals(from.world()) || dx * dx + dy * dy + dz * dz > range * range) return;
            VoicechatConnection receiver = api.getConnectionOf(other);
            if (receiver != null) api.sendEntitySoundPacketTo(receiver, packet);
        });
    }
}
