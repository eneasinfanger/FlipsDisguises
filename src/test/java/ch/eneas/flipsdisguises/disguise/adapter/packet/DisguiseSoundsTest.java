package ch.eneas.flipsdisguises.disguise.adapter.packet;

import com.github.retrooper.packetevents.protocol.sound.Sound;
import com.github.retrooper.packetevents.protocol.sound.StaticSound;
import com.github.retrooper.packetevents.resources.ResourceLocation;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DisguiseSoundsTest {

    /** Real mapping logic, with the Bukkit sound registry replaced by a fixed set of existing sound keys. */
    private static DisguiseSounds soundsKnowing(Set<String> existing) {
        DisguiseSounds sounds = Mockito.mock(DisguiseSounds.class, Mockito.CALLS_REAL_METHODS);
        Mockito.doAnswer(inv -> existing.contains(inv.<String>getArgument(0))).when(sounds).soundExists(Mockito.anyString());
        return sounds;
    }

    private static Sound sound(String key) {
        return new StaticSound(new ResourceLocation("minecraft", key), null);
    }

    private static String id(Sound sound) {
        return sound == null ? null : sound.getSoundId().toString();
    }

    private static final Set<String> COW_SOUNDS = Set.of(
        "entity.cow.ambient", "entity.cow.hurt", "entity.cow.death", "entity.cow.step"
    );

    @Test
    void attackFallsBackToHurtWhenMobHasNoAttackSound() {
        Sound mapped = soundsKnowing(COW_SOUNDS).mapDisguiseSound(sound("entity.iron_golem.attack"), EntityType.COW);
        assertEquals("minecraft:entity.cow.hurt", id(mapped));
    }

    @Test
    void attackUsesTheMobsOwnAttackSoundWhenItHasOne() {
        DisguiseSounds sounds = soundsKnowing(Set.of("entity.ravager.attack", "entity.ravager.hurt"));
        assertEquals("minecraft:entity.ravager.attack",
            id(sounds.mapDisguiseSound(sound("entity.iron_golem.attack"), EntityType.RAVAGER)));
    }

    @Test
    void attackFallsBackToAmbientWhenThereIsNoHurtEither() {
        DisguiseSounds sounds = soundsKnowing(Set.of("entity.cow.ambient"));
        assertEquals("minecraft:entity.cow.ambient",
            id(sounds.mapDisguiseSound(sound("entity.iron_golem.attack"), EntityType.COW)));
    }

    @Test
    void hurtVariantsMapToHurt() {
        assertEquals("minecraft:entity.cow.hurt",
            id(soundsKnowing(COW_SOUNDS).mapDisguiseSound(sound("entity.player.hurt_on_fire"), EntityType.COW)));
    }

    @Test
    void deathAndAmbientAliasesMap() {
        DisguiseSounds sounds = soundsKnowing(COW_SOUNDS);
        assertEquals("minecraft:entity.cow.death", id(sounds.mapDisguiseSound(sound("entity.player.death"), EntityType.COW)));
        assertEquals("minecraft:entity.cow.ambient", id(sounds.mapDisguiseSound(sound("entity.villager.idle"), EntityType.COW)));
    }

    @Test
    void sameSoundOnTheMobIsPreferredOverTheRoleFallback() {
        assertEquals("minecraft:entity.cow.step",
            id(soundsKnowing(COW_SOUNDS).mapDisguiseSound(sound("entity.zombie.step"), EntityType.COW)));
    }

    @Test
    void soundWithoutARoleAndWithoutAnExactMatchIsLeftAlone() {
        assertNull(soundsKnowing(COW_SOUNDS).mapDisguiseSound(sound("entity.player.levelup"), EntityType.COW));
    }

    @Test
    void genericSoundsAreNotMappedByExactMatch() {
        assertNull(soundsKnowing(Set.of("entity.cow.explode")).mapDisguiseSound(sound("entity.generic.explode"), EntityType.COW));
    }

    @Test
    void nonEntitySoundsAndSoundsAlreadyOfTheMobAreLeftAlone() {
        DisguiseSounds sounds = soundsKnowing(COW_SOUNDS);
        assertNull(sounds.mapDisguiseSound(sound("block.grass.step"), EntityType.COW));
        assertNull(sounds.mapDisguiseSound(sound("entity.cow.hurt"), EntityType.COW));
    }

    @Test
    void requiredPrefixRestrictsMappingToTheRealEntitysOwnSounds() {
        DisguiseSounds sounds = soundsKnowing(COW_SOUNDS);
        assertNull(sounds.mapDisguiseSound(sound("entity.zombie.hurt"), EntityType.COW, "entity.iron_golem"));
        assertEquals("minecraft:entity.cow.hurt",
            id(sounds.mapDisguiseSound(sound("entity.iron_golem.hurt"), EntityType.COW, "entity.iron_golem")));
    }

    @Test
    void fallbacksAreOrderedByRole() {
        assertEquals(List.of("attack", "hurt", "ambient"), DisguiseSounds.fallbacksFor("attack.strong"));
        assertEquals(List.of(), DisguiseSounds.fallbacksFor("levelup"));
    }
}
