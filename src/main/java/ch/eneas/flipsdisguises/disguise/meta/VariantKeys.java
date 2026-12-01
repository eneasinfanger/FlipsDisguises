package ch.eneas.flipsdisguises.disguise.meta;

import net.kyori.adventure.key.Key;

import java.util.List;
import java.util.stream.Stream;

/**
 * The variant keys a mob disguise can show. Variants are plain namespaced keys rather than Bukkit types because those
 * types changed shape between server versions (enum, class, interface) and a plugin built against one fails on another.
 */
public final class VariantKeys {

    public static final List<Key> COW = keys("cold", "temperate", "warm");
    public static final List<Key> PIG = keys("cold", "temperate", "warm");
    public static final List<Key> CHICKEN = keys("cold", "temperate", "warm");
    public static final List<Key> FROG = keys("temperate", "cold", "warm");
    public static final List<Key> CAT = keys(
        "all_black", "black", "british_shorthair", "calico", "jellie", "persian", "ragdoll", "red", "siamese",
        "tabby", "white"
    );
    public static final List<Key> WOLF = keys(
        "pale", "spotted", "snowy", "black", "ashen", "rusty", "woods", "chestnut", "striped"
    );
    public static final List<Key> VILLAGER_TYPE = keys(
        "desert", "jungle", "plains", "savanna", "snow", "swamp", "taiga"
    );
    public static final List<Key> VILLAGER_PROFESSION = keys(
        "armorer", "butcher", "cartographer", "cleric", "farmer", "fisherman", "fletcher", "leatherworker",
        "librarian", "mason", "nitwit", "none", "shepherd", "toolsmith", "weaponsmith"
    );

    private VariantKeys() {
    }

    /** The upper-case path of {@code key}, the form the packet-side lookups use ({@code minecraft:cold} to {@code COLD}). */
    public static String path(Key key) {
        return key.value().toUpperCase(java.util.Locale.ROOT).replace('-', '_');
    }

    private static List<Key> keys(String... names) {
        return Stream.of(names).map(n -> Key.key(Key.MINECRAFT_NAMESPACE, n)).toList();
    }
}
