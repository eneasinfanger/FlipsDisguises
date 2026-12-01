package ch.eneas.flipsdisguises.compat;

import ch.eneas.PluginMain;
import ch.eneas.flipsdisguises.compat.ClassFileRefs.Kind;
import ch.eneas.flipsdisguises.compat.ClassFileRefs.Ref;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

/**
 * The plugin is compiled against one Paper API (the oldest supported) but must run on every newer one. This lists
 * every Bukkit/Paper/Adventure member the compiled classes use and checks that it still exists, in the same form, on
 * each API jar fetched into {@code target/compat-apis/paper} (see the maven-dependency-plugin in the pom). A change
 * that compiles but breaks a supported server version fails here, with the member and the version named.
 */
class ApiCompatibilityTest {

    private static final List<String> API_PACKAGES = List.of("org/bukkit/", "io/papermc/", "com/destroystokyo/", "net/kyori/");

    private static Path basedir() {
        return Path.of(System.getProperty("basedir", ".")).toAbsolutePath();
    }

    private static Path pluginClasses() throws Exception {
        return Path.of(PluginMain.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    }

    @TestFactory
    Stream<DynamicTest> everyReferencedMemberExistsOnEverySupportedApi() throws Exception {
        Set<Ref> refs = ClassFileRefs.readDirectory(pluginClasses(), API_PACKAGES);
        // A scan that finds nothing would pass vacuously; the plugin uses hundreds of API members.
        assertTrue(refs.size() > 100, "Only " + refs.size() + " API references found, the class scan is broken");

        List<Path> apis = apiJars();
        assertFalse(apis.isEmpty(), "No Paper API jars in " + basedir().resolve("target/compat-apis/paper")
            + ". They are fetched by the maven-dependency-plugin during process-test-resources, so run this through Maven.");
        List<URL> shared = sharedClasspath();

        return apis.stream().map(jar -> {
            String version = jar.getFileName().toString().replaceAll("^paper-api-|\\.jar$", "");
            return dynamicTest("Paper " + version, () -> {
                List<URL> urls = new ArrayList<>();
                urls.add(jar.toUri().toURL());
                urls.addAll(shared);
                try (URLClassLoader loader = new URLClassLoader(urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
                    ApiResolver resolver = new ApiResolver(loader);
                    List<String> problems = refs.stream()
                        .map(r -> resolver.problemWith(r).orElse(null))
                        .filter(p -> p != null)
                        .distinct()
                        .toList();
                    assertTrue(problems.isEmpty(), () -> "The plugin uses " + problems.size() + " API member(s) that Paper "
                        + version + " does not have in the same form:\n  " + String.join("\n  ", problems));
                }
            });
        });
    }

    @Test
    void theOldestAndNewestSupportedVersionsAreCovered() throws IOException {
        List<String> names = apiJars().stream().map(p -> p.getFileName().toString()).toList();
        assertTrue(names.contains("paper-api-1.20.6.jar"), "the oldest supported API must be checked: " + names);
        assertTrue(names.stream().anyMatch(n -> n.startsWith("paper-api-1.21.")), "a 1.21.x API must be checked: " + names);
    }

    // --- the checker itself: it must be able to fail, or a green run proves nothing ---

    @Test
    void readerFindsTheReferencesOfAKnownClass() throws Exception {
        byte[] bytes = Files.readAllBytes(pluginClasses().resolve("ch/eneas/flipsdisguises/compat/ServerVersions.class"));
        List<Ref> refs = ClassFileRefs.read(bytes);
        assertTrue(refs.contains(new Ref(Kind.METHOD, "org/bukkit/Bukkit", "getMinecraftVersion", "()Ljava/lang/String;")),
            "expected Bukkit.getMinecraftVersion among " + refs);
    }

    @Test
    void resolverAcceptsRealMembersAndRejectsInvalidOnes() {
        ApiResolver resolver = new ApiResolver(getClass().getClassLoader());

        assertTrue(resolver.problemWith(new Ref(Kind.INTERFACE_METHOD, "org/bukkit/entity/Player", "getName", "()Ljava/lang/String;")).isEmpty(),
            "getName is inherited from a super-interface and must resolve");
        assertTrue(resolver.problemWith(new Ref(Kind.FIELD, "org/bukkit/entity/EntityType", "PIG", "Lorg/bukkit/entity/EntityType;")).isEmpty());

        assertTrue(resolver.problemWith(new Ref(Kind.INTERFACE_METHOD, "org/bukkit/entity/Player", "noSuchMethod", "()V")).isPresent(),
            "missing method");
        assertTrue(resolver.problemWith(new Ref(Kind.INTERFACE_METHOD, "org/bukkit/entity/Player", "getName", "(I)Ljava/lang/String;")).isPresent(),
            "right name, wrong descriptor");
        assertTrue(resolver.problemWith(new Ref(Kind.FIELD, "org/bukkit/entity/EntityType", "NO_SUCH_MOB", "Lorg/bukkit/entity/EntityType;")).isPresent(),
            "missing field");
        assertTrue(resolver.problemWith(new Ref(Kind.METHOD, "org/bukkit/NoSuchClass", "x", "()V")).isPresent(),
            "missing class");
        assertEquals(
            true,
            resolver.problemWith(new Ref(Kind.METHOD, "org/bukkit/entity/Player", "getName", "()Ljava/lang/String;"))
                .orElse("").contains("now an interface"),
            "calling an interface with invokevirtual must be reported as an incompatible class change"
        );
    }

    // --- classpath plumbing ---

    private static List<Path> apiJars() throws IOException {
        Path dir = basedir().resolve("target/compat-apis/paper");
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(p -> p.getFileName().toString().matches("paper-api-.*\\.jar")).sorted().toList();
        }
    }

    /**
     * What every API version is loaded with besides its own jar: a recent Adventure (the older one on the plugin's own
     * classpath can't link the newer APIs) and the rest of the test classpath (guava, gson, ...), minus the API jar
     * and Adventure of the build itself and the plugin's own classes.
     */
    private static List<URL> sharedClasspath() throws Exception {
        List<URL> urls = new ArrayList<>();
        Path libs = basedir().resolve("target/compat-apis/libs");
        if (Files.isDirectory(libs)) {
            try (Stream<Path> files = Files.list(libs)) {
                for (Path p : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".jar")).sorted()::iterator) {
                    urls.add(p.toUri().toURL());
                }
            }
        }
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        for (String entry : classpath.split(File.pathSeparator)) {
            String name = Path.of(entry).getFileName().toString();
            boolean excluded = name.startsWith("paper-api")
                || name.startsWith("adventure-")
                || name.startsWith("examination-")
                || name.startsWith("option-")
                || entry.replace('\\', '/').matches(".*/target/(test-)?classes/?$");
            if (!excluded) {
                urls.add(Path.of(entry).toUri().toURL());
            }
        }
        return urls;
    }
}
