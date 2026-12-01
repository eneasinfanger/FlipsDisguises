package ch.eneas.flipsdisguises.command.args.disgopts;

import ch.eneas.flipsdisguises.compat.ServerVersions;
import ch.eneas.flipsdisguises.disguise.domain.MobDisguiseOptions;
import ch.eneas.flipsdisguises.disguise.meta.EntityCategory;
import ch.eneas.flipsdisguises.disguise.meta.Since;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MobDisguiseFlagVersionTest {

    @AfterEach
    void reset() {
        ServerVersions.overrideForTesting(null);
    }

    private static MobDisguiseFlag flag(String since) {
        return new MobDisguiseFlag("variant", null, null,
            EnumSet.of(EntityType.COW), EnumSet.noneOf(EntityCategory.class), since);
    }

    @Test
    void flagIsHiddenOnServersOlderThanItsOption() {
        ServerVersions.overrideForTesting("1.21.4");
        assertFalse(flag("1.21.5").isValidFor(EntityType.COW));
    }

    @Test
    void flagAppearsOnceTheServerHasTheOption() {
        ServerVersions.overrideForTesting("1.21.5");
        assertTrue(flag("1.21.5").isValidFor(EntityType.COW));
        ServerVersions.overrideForTesting("1.21.11");
        assertTrue(flag("1.21.5").isValidFor(EntityType.COW));
    }

    @Test
    void flagWithoutAVersionIsAlwaysAvailable() {
        ServerVersions.overrideForTesting("1.20.5");
        assertTrue(flag(null).isValidFor(EntityType.COW));
        assertFalse(flag(null).isValidFor(EntityType.PIG));
    }

    /** Guards the wiring: the options added in 1.21.5 must stay marked, everything else must stay unmarked. */
    @Test
    void onlyTheOptionsAddedIn1215AreMarked() {
        Map<String, String> marked = new TreeMap<>();
        for (var field : MobDisguiseOptions.class.getDeclaredFields()) {
            Since since = field.getAnnotation(Since.class);
            if (since != null) {
                marked.put(field.getName(), since.value());
            }
        }
        assertEquals(
            Map.of("cowVariant", "1.21.5", "pigVariant", "1.21.5", "chickenVariant", "1.21.5"),
            marked
        );
        Set<String> alwaysThere = Set.of("catVariant", "wolfVariant", "frogVariant", "profession", "villagerType");
        for (String name : alwaysThere) {
            assertFalse(marked.containsKey(name), name + " exists on 1.20.5 and must not be hidden");
        }
    }
}
