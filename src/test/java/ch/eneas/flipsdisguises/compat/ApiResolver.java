package ch.eneas.flipsdisguises.compat;

import ch.eneas.flipsdisguises.compat.ClassFileRefs.Kind;
import ch.eneas.flipsdisguises.compat.ClassFileRefs.Ref;

import java.lang.invoke.MethodType;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;

/**
 * Checks whether a member a class was compiled against exists, in the same form, on another version of the API: the
 * class must exist, the member must be found on it or a supertype with the exact descriptor, and a class must not have
 * turned into an interface (or the reverse), which fails at runtime with an {@link IncompatibleClassChangeError}.
 */
final class ApiResolver {

    private final ClassLoader loader;

    ApiResolver(ClassLoader loader) {
        this.loader = loader;
    }

    /** @return what is wrong with {@code ref}, or empty if it resolves */
    Optional<String> problemWith(Ref ref) {
        Class<?> c;
        try {
            c = Class.forName(ref.owner().replace('/', '.'), false, loader);
        } catch (ClassNotFoundException e) {
            return Optional.of("class is missing: " + ref.owner());
        } catch (LinkageError e) {
            return Optional.of("class can't be linked (" + e + "): " + ref.owner());
        }
        try {
            if (ref.kind() == Kind.FIELD) {
                return hasField(c, ref.name()) ? Optional.empty() : Optional.of("field is missing: " + ref);
            }
            boolean refersToInterface = ref.kind() == Kind.INTERFACE_METHOD;
            if (refersToInterface != c.isInterface()) {
                return Optional.of("%s is %s but the plugin calls it as %s: %s".formatted(
                    ref.owner(),
                    c.isInterface() ? "now an interface" : "no longer an interface",
                    refersToInterface ? "an interface" : "a class",
                    ref));
            }
            return hasMethod(c, ref.name(), ref.descriptor()) ? Optional.empty() : Optional.of("method is missing: " + ref);
        } catch (LinkageError e) {
            return Optional.of("can't be linked (" + e + "): " + ref);
        }
    }

    private static boolean hasField(Class<?> c, String name) {
        if (c == null) {
            return false;
        }
        for (Field f : c.getDeclaredFields()) {
            if (f.getName().equals(name)) {
                return true;
            }
        }
        if (hasField(c.getSuperclass(), name)) {
            return true;
        }
        for (Class<?> i : c.getInterfaces()) {
            if (hasField(i, name)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasMethod(Class<?> c, String name, String descriptor) {
        if (c == null) {
            return false;
        }
        if (name.equals("<init>")) {
            for (Constructor<?> k : c.getDeclaredConstructors()) {
                if (MethodType.methodType(void.class, k.getParameterTypes()).toMethodDescriptorString().equals(descriptor)) {
                    return true;
                }
            }
            return false;
        }
        for (Method m : c.getDeclaredMethods()) {
            if (m.getName().equals(name)
                && MethodType.methodType(m.getReturnType(), m.getParameterTypes()).toMethodDescriptorString().equals(descriptor)) {
                return true;
            }
        }
        if (hasMethod(c.getSuperclass(), name, descriptor)) {
            return true;
        }
        for (Class<?> i : c.getInterfaces()) {
            if (hasMethod(i, name, descriptor)) {
                return true;
            }
        }
        // An interface also has the methods of Object.
        return c.isInterface() && hasMethod(Object.class, name, descriptor);
    }
}
