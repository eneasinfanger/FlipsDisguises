package ch.eneas.flipsdisguises.disguise.adapter.packet;

import ch.eneas.PluginMain;
import ch.eneas.flipsdisguises.plugin.SyncTaskRunner;
import ch.eneas.flips.loader.api.Inject;
import ch.eneas.flips.loader.api.Injectable;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import ch.eneas.flipsdisguises.compat.OptionalEvents;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Keeps the cached equipment of disguised entities in step with what the server says they wear. */
@Injectable
public final class EquipmentTracker {

    private final PluginMain plugin;
    private final SyncTaskRunner syncTasks;
    private final DisguiseRegistry registry;
    private final SelfDecoyManager decoys;
    private volatile BukkitTask pollTask;

    @Inject
    public EquipmentTracker(PluginMain plugin, SyncTaskRunner syncTasks, DisguiseRegistry registry, SelfDecoyManager decoys) {
        this.plugin = plugin;
        this.syncTasks = syncTasks;
        this.registry = registry;
        this.decoys = decoys;
    }

    /** Polls for changes; only needed on servers without {@code EntityEquipmentChangedEvent}. */
    public void startPolling() {
        if (pollTask == null) {
            pollTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::pollEquipment, 5L, 5L);
        }
    }

    public void stop() {
        if (pollTask != null) {
            pollTask.cancel();
            pollTask = null;
        }
    }

    private static final List<EquipmentSlot> EQUIPMENT_WRITE_ORDER = List.of(
        EquipmentSlot.MAIN_HAND,
        EquipmentSlot.OFF_HAND,
        EquipmentSlot.BOOTS,
        EquipmentSlot.LEGGINGS,
        EquipmentSlot.CHEST_PLATE,
        EquipmentSlot.HELMET
    );
    /**
     * Fires through {@link OptionalEvents} where the server has {@code EntityEquipmentChangedEvent}; elsewhere
     * {@link #pollEquipment()} covers the same ground.
     */
    void onEquipmentChanged(LivingEntity le) {
        if (registry.isDisguised(le.getUniqueId())) {
            refreshEquipmentPeFromBukkit(le);
        }
    }

    /** Fallback for servers without the equipment-changed event: re-reads disguised entities and applies real changes. */
    void pollEquipment() {
        for (UUID id : registry.states().keySet()) {
            Entity e = plugin.getServer().getEntity(id);
            if (e instanceof LivingEntity le && le.isValid()) {
                EnumMap<EquipmentSlot, ItemStack> now = readEquipmentPe(le);
                if (!now.equals(registry.equipmentOf(id))) {
                    refreshEquipmentPeFromBukkit(le);
                }
            }
        }
    }

    /** The held slot changes after the event fires, so the item is read again next tick. */
    void onHeldSlotChanged(Player p) {
        if (registry.isDisguised(p.getUniqueId())) {
            // The event fires before the held slot changes; read it again next tick.
            syncTasks.runSync(() -> {
                if (p.isOnline()) {
                    refreshEquipmentPeFromBukkit(p);
                }
            });
        }
    }

    void refreshEquipmentPeFromBukkit(LivingEntity subject) {
        if (!subject.isValid()) {
            return;
        }
        if (!registry.isDisguised(subject.getUniqueId())) {
            return;
        }
        EnumMap<EquipmentSlot, ItemStack> m = readEquipmentPe(subject);
        registry.setEquipment(subject.getUniqueId(), m);
        decoys.syncDecoyEquipment(subject.getUniqueId(), m);
    }

    EnumMap<EquipmentSlot, ItemStack> readEquipmentPe(LivingEntity subject) {
        EntityEquipment be = subject.getEquipment();
        EnumMap<EquipmentSlot, ItemStack> m = new EnumMap<>(EquipmentSlot.class);
        if (be == null) {
            for (EquipmentSlot s : EQUIPMENT_WRITE_ORDER) {
                m.put(s, ItemStack.EMPTY);
            }
        } else {
            m.put(EquipmentSlot.MAIN_HAND, EquipmentTracker.peItem(mainHandBukkitStack(subject, be)));
            m.put(EquipmentSlot.OFF_HAND, EquipmentTracker.peItem(be.getItemInOffHand()));
            m.put(EquipmentSlot.BOOTS, EquipmentTracker.peItem(be.getBoots()));
            m.put(EquipmentSlot.LEGGINGS, EquipmentTracker.peItem(be.getLeggings()));
            m.put(EquipmentSlot.CHEST_PLATE, EquipmentTracker.peItem(be.getChestplate()));
            m.put(EquipmentSlot.HELMET, EquipmentTracker.peItem(be.getHelmet()));
        }
        return m;
    }

    /**
     * Hotbar selection for players must use inventory held slot; {@link EntityEquipment#getItemInMainHand()} can lag
     * behind the selected stack for a tick.
     */
    static org.bukkit.inventory.ItemStack mainHandBukkitStack(LivingEntity le, EntityEquipment be) {
        if (le instanceof Player p) {
            return p.getInventory().getItem(p.getInventory().getHeldItemSlot());
        }
        return be.getItemInMainHand();
    }

    static List<Equipment> toOrderedEquipmentList(Map<EquipmentSlot, ItemStack> slots) {
        List<Equipment> out = new ArrayList<>(EQUIPMENT_WRITE_ORDER.size());
        for (EquipmentSlot s : EQUIPMENT_WRITE_ORDER) {
            ItemStack it = slots.get(s);
            out.add(new Equipment(s, it == null ? ItemStack.EMPTY : it));
        }
        return out;
    }

    static ItemStack peItem(org.bukkit.inventory.ItemStack bukkit) {
        if (bukkit == null || bukkit.getType().isAir()) {
            return ItemStack.EMPTY;
        }
        try {
            return SpigotConversionUtil.fromBukkitItemStack(bukkit);
        } catch (Throwable ignored) {
            return ItemStack.EMPTY;
        }
    }

}
