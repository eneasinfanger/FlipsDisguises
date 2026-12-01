package ch.eneas.flipsdisguises.disguise.adapter.packet;

import ch.eneas.flipsdisguises.compat.ServerVersions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MobDisguiseSyntheticMetadataTest {

    @AfterEach
    void reset() {
        ServerVersions.overrideForTesting(null);
        MobDisguiseSyntheticMetadata.resetLayoutForTesting();
    }

    private static void onServer(String version) {
        ServerVersions.overrideForTesting(version);
        MobDisguiseSyntheticMetadata.resetLayoutForTesting();
    }

    @Test
    void playerIndicesBeforeTheAvatarClass() {
        onServer("1.21.8");
        assertEquals(18, MobDisguiseSyntheticMetadata.avatarMainHandIndex());
        assertEquals(17, MobDisguiseSyntheticMetadata.avatarSkinPartsIndex());
    }

    @Test
    void playerIndicesFromTheAvatarClassOn() {
        onServer("1.21.9");
        assertEquals(15, MobDisguiseSyntheticMetadata.avatarMainHandIndex());
        assertEquals(16, MobDisguiseSyntheticMetadata.avatarSkinPartsIndex());

        onServer("1.21.11");
        assertEquals(15, MobDisguiseSyntheticMetadata.avatarMainHandIndex());
        assertEquals(16, MobDisguiseSyntheticMetadata.avatarSkinPartsIndex());

        onServer("26.1");
        assertEquals(15, MobDisguiseSyntheticMetadata.avatarMainHandIndex());
        assertEquals(16, MobDisguiseSyntheticMetadata.avatarSkinPartsIndex());
    }

    @Test
    void oldestSupportedServerUsesTheOldLayout() {
        onServer("1.20.5");
        assertEquals(18, MobDisguiseSyntheticMetadata.avatarMainHandIndex());
        assertEquals(17, MobDisguiseSyntheticMetadata.avatarSkinPartsIndex());
    }
}
