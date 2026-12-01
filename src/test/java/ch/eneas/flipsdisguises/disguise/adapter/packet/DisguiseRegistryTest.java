package ch.eneas.flipsdisguises.disguise.adapter.packet;

import ch.eneas.flipsdisguises.disguise.domain.MobDisguiseOptions;
import ch.eneas.flipsdisguises.disguise.domain.PlayerDisguiseOptions;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DisguiseRegistryTest {

    private final DisguiseRegistry registry = new DisguiseRegistry();
    private final UUID subject = UUID.randomUUID();

    @Test
    void putReplacesTheWholeDisguiseAndReturnsThePrevious() {
        assertNull(registry.put(subject, EntityType.PIG, MobDisguiseOptions.DEFAULT, null));
        DisguiseRegistry.DisguiseState previous = registry.put(subject, EntityType.COW, null, null);

        assertEquals(EntityType.PIG, previous.type());
        assertEquals(EntityType.COW, registry.typeOf(subject));
        assertSame(MobDisguiseOptions.DEFAULT, registry.optionsOf(subject));
    }

    @Test
    void undisguisedSubjectHasNoStateAndDefaultOptions() {
        assertFalse(registry.isDisguised(subject));
        assertNull(registry.typeOf(subject));
        assertNull(registry.typeOf(null));
        assertSame(MobDisguiseOptions.DEFAULT, registry.optionsOf(subject));
        assertTrue(registry.isEmpty());
    }

    @Test
    void removeClearsEntityIdAndEquipmentAndReturnsTheState() {
        registry.put(subject, EntityType.PIG, MobDisguiseOptions.DEFAULT, null);
        registry.bindEntityId(subject, 42);
        registry.setEquipment(subject, Map.of());

        DisguiseRegistry.DisguiseState removed = registry.remove(subject);

        assertEquals(EntityType.PIG, removed.type());
        assertNull(registry.subjectOf(42));
        assertNull(registry.equipmentOf(subject));
        assertFalse(registry.isDisguised(subject));
    }

    @Test
    void bindEntityIdMovesTheIdAndIgnoresUndisguisedSubjects() {
        registry.bindEntityId(subject, 1);
        assertFalse(registry.hasEntityId(1));

        registry.put(subject, EntityType.PIG, MobDisguiseOptions.DEFAULT, null);
        registry.bindEntityId(subject, 1);
        registry.bindEntityId(subject, 2);

        assertFalse(registry.hasEntityId(1));
        assertEquals(subject, registry.subjectOf(2));
        assertEquals(EntityType.PIG, registry.stateOfEntity(2).type());
    }

    @Test
    void equipmentSnapshotsAreImmutableAndReplacedWholesale() {
        registry.setEquipment(subject, Map.of());
        Map<EquipmentSlot, ItemStack> snapshot = registry.equipmentOf(subject);

        assertTrue(snapshot.isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.put(EquipmentSlot.OFF_HAND, null));
        assertSame(snapshot, registry.mergeEquipment(subject, List.of()).isEmpty() ? snapshot : null);
    }

    @Test
    void decoyIdsAreTrackedPerSubject() {
        registry.putDecoy(subject, new DisguiseRegistry.Decoy(1_600_000_000, UUID.randomUUID()));

        assertTrue(registry.isDecoyId(1_600_000_000));
        assertEquals(1_600_000_000, registry.decoyOf(subject).entityId());
        registry.removeDecoy(subject);
        assertFalse(registry.isDecoyId(1_600_000_000));
    }

    @Test
    void appearanceFollowsTheEntityIdAfterRespawn() {
        registry.putAppearance(subject, 10, PlayerDisguiseOptions.DEFAULT);
        registry.rebindAppearance(subject, 11);

        assertNull(registry.appearanceSubjectOf(10));
        assertEquals(subject, registry.appearanceSubjectOf(11));

        registry.removeAppearance(subject);
        assertFalse(registry.hasAppearance(subject));
        assertNull(registry.appearanceSubjectOf(11));
    }

    @Test
    void blankSpoofedNameClearsIt() {
        registry.setSpoofedName(subject, "Notch");
        assertEquals("Notch", registry.spoofedNameOf(subject));

        registry.setSpoofedName(subject, " ");
        assertNull(registry.spoofedNameOf(subject));
    }
}
