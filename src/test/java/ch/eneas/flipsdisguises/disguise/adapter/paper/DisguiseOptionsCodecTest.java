package ch.eneas.flipsdisguises.disguise.adapter.paper;

import ch.eneas.flipsdisguises.disguise.domain.MobDisguiseOptions;
import ch.eneas.flipsdisguises.disguise.domain.PlayerDisguiseOptions;
import com.google.gson.JsonObject;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.util.TriState;
import org.bukkit.entity.Axolotl;
import org.bukkit.entity.Pose;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DisguiseOptionsCodecTest {

    @Test
    void playerOptionsRoundTrip() {
        PlayerDisguiseOptions options = PlayerDisguiseOptions.DEFAULT
            .withDisplayName(Component.text("Steve"))
            .withGlowing(true)
            .withPose(Pose.SNEAKING)
            .withBurning(TriState.TRUE)
            .withSize(2.5)
            .withLeftHanded(true)
            .withCape(false);

        PlayerDisguiseOptions read = DisguiseOptionsCodec.playerFromJson(DisguiseOptionsCodec.toJson(options));

        assertEquals(Component.text("Steve"), read.displayName());
        assertEquals(true, read.glowing());
        assertEquals(Pose.SNEAKING, read.pose());
        assertEquals(TriState.TRUE, read.burning());
        assertEquals(2.5, read.size());
        assertEquals(true, read.leftHanded());
        assertEquals(false, read.cape());
        assertNull(read.silent());
    }

    @Test
    void mobVariantsRoundTripAsKeys() {
        MobDisguiseOptions options = MobDisguiseOptions.DEFAULT
            .withCatVariant(Key.key("minecraft:calico"))
            .withWolfVariant(Key.key("minecraft:ashen"))
            .withProfession(Key.key("minecraft:farmer"))
            .withVillagerType(Key.key("minecraft:desert"))
            .withBaby(true);

        JsonObject json = DisguiseOptionsCodec.toJson(options);
        MobDisguiseOptions read = DisguiseOptionsCodec.mobFromJson(json);

        assertEquals(Key.key("minecraft:calico"), read.catVariant());
        assertEquals(Key.key("minecraft:ashen"), read.wolfVariant());
        assertEquals(Key.key("minecraft:farmer"), read.profession());
        assertEquals(Key.key("minecraft:desert"), read.villagerType());
        assertEquals(true, read.baby());
        assertNull(read.cowVariant());
    }

    /** Saved disguises from before variants became keys stored the same {@code namespace:value} string. */
    @Test
    void storedKeyStringsFromEarlierVersionsStillLoad() {
        JsonObject json = new JsonObject();
        json.addProperty("pigVariant", "minecraft:cold");
        json.addProperty("axolotlVariant", "LUCY");

        MobDisguiseOptions read = DisguiseOptionsCodec.mobFromJson(json);

        assertEquals(Key.key("minecraft:cold"), read.pigVariant());
        assertEquals(Axolotl.Variant.LUCY, read.axolotlVariant());
    }

    @Test
    void skinPartsShowEveryLayerUnlessSwitchedOff() {
        assertEquals((byte) 0x7F, PlayerDisguiseOptions.DEFAULT.skinPartsMask());
        assertEquals(
            (byte) (0x7F & ~PlayerDisguiseOptions.PART_CAPE),
            PlayerDisguiseOptions.DEFAULT.withCape(false).skinPartsMask()
        );
    }
}
