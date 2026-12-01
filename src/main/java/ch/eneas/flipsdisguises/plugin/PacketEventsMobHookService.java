package ch.eneas.flipsdisguises.plugin;

import ch.eneas.flips.loader.api.Inject;
import ch.eneas.flips.loader.api.Injectable;
import ch.eneas.flips.loader.api.Service;
import ch.eneas.flipsdisguises.disguise.adapter.packet.DisguiseEventListener;
import ch.eneas.flipsdisguises.disguise.adapter.packet.DisguiseSounds;
import ch.eneas.flipsdisguises.disguise.adapter.packet.EquipmentTracker;
import ch.eneas.flipsdisguises.disguise.adapter.packet.MobDisguiseEntityMapping;
import ch.eneas.flipsdisguises.disguise.adapter.packet.PacketDisguiseRenderPort;

@Injectable
public final class PacketEventsMobHookService implements Service {

    private final PacketDisguiseRenderPort mobDisguise;
    private final DisguiseEventListener eventListener;
    private final DisguiseSounds sounds;
    private final EquipmentTracker equipment;

    @Inject
    public PacketEventsMobHookService(
        PacketDisguiseRenderPort mobDisguise,
        DisguiseEventListener eventListener,
        DisguiseSounds sounds,
        EquipmentTracker equipment
    ) {
        this.mobDisguise = mobDisguise;
        this.eventListener = eventListener;
        this.sounds = sounds;
        this.equipment = equipment;
    }

    @Override
    public void startup() {
        mobDisguise.registerPacketListener();
        sounds.start();
        eventListener.registerOptionalEvents();
        MobDisguiseEntityMapping.supportedCount();
    }

    @Override
    public void shutdown() {
        mobDisguise.unregisterPacketListener();
        sounds.stop();
        equipment.stop();
    }
}
