package ch.eneas.flipsdisguises.compat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerVersionsTest {

    @AfterEach
    void reset() {
        ServerVersions.overrideForTesting(null);
    }

    @Test
    void comparesNumericallyNotAlphabetically() {
        assertTrue(ServerVersions.compare("1.21.10", "1.21.9") > 0);
        assertTrue(ServerVersions.compare("1.20.5", "1.20.10") < 0);
        assertEquals(0, ServerVersions.compare("1.21", "1.21.0"));
    }

    @Test
    void newYearlyVersionsSortAfterOldOnes() {
        assertTrue(ServerVersions.compare("26.1", "1.21.11") > 0);
        assertTrue(ServerVersions.compare("26.1.2", "26.1") > 0);
    }

    @Test
    void ignoresSuffixesOnAPart() {
        assertEquals(0, ServerVersions.compare("1.21-rc1", "1.21"));
        assertTrue(ServerVersions.compare("1.20.6-pre2", "1.20.5") > 0);
    }

    @Test
    void minimumIsTheFirstSupportedVersion() {
        ServerVersions.overrideForTesting("1.20.4");
        assertFalse(ServerVersions.isSupported());
        ServerVersions.overrideForTesting("1.20.5");
        assertTrue(ServerVersions.isSupported());
        ServerVersions.overrideForTesting("1.21.10");
        assertTrue(ServerVersions.isSupported());
        ServerVersions.overrideForTesting("26.1");
        assertTrue(ServerVersions.isSupported());
    }
}
