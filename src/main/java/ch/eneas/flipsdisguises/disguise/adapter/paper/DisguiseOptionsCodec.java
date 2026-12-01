package ch.eneas.flipsdisguises.disguise.adapter.paper;

import ch.eneas.flipsdisguises.disguise.domain.MobDisguiseOptions;
import ch.eneas.flipsdisguises.disguise.domain.PlayerDisguiseOptions;
import com.google.gson.JsonObject;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * JSON form of {@link MobDisguiseOptions} and {@link PlayerDisguiseOptions}. Walks the option fields reflectively,
 * so a new option is persisted without touching this class as long as it is a boolean, int, double, component,
 * enum or namespaced key.
 */
final class DisguiseOptionsCodec {

    private static final Logger LOG = LoggerFactory.getLogger(DisguiseOptionsCodec.class);

    private DisguiseOptionsCodec() {
    }

    static JsonObject toJson(Object options) {
        JsonObject out = new JsonObject();
        for (Field f : optionFields(options.getClass())) {
            try {
                Object v = f.get(options);
                if (v == null) {
                    continue;
                }
                if (v instanceof Boolean b) {
                    out.addProperty(f.getName(), b);
                } else if (v instanceof Integer i) {
                    out.addProperty(f.getName(), i);
                } else if (v instanceof Double d) {
                    out.addProperty(f.getName(), d);
                } else if (v instanceof Component c) {
                    out.addProperty(f.getName(), GsonComponentSerializer.gson().serialize(c));
                } else if (v instanceof Enum<?> e) {
                    out.addProperty(f.getName(), e.name());
                } else if (v instanceof Key k) {
                    out.addProperty(f.getName(), k.asString());
                } else {
                    LOG.warn("Not persisting disguise option '{}': unsupported type {}", f.getName(), v.getClass().getName());
                }
            } catch (ReflectiveOperationException | RuntimeException ex) {
                LOG.warn("Not persisting disguise option '{}'", f.getName(), ex);
            }
        }
        return out;
    }

    static MobDisguiseOptions mobFromJson(JsonObject json) {
        return fromJson(MobDisguiseOptions.class, json);
    }

    static PlayerDisguiseOptions playerFromJson(JsonObject json) {
        return fromJson(PlayerDisguiseOptions.class, json);
    }

    private static <T> T fromJson(Class<T> type, JsonObject json) {
        T options;
        try {
            options = type.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Options class needs a public no-arg constructor: " + type.getName(), ex);
        }
        for (Field f : optionFields(type)) {
            if (!json.has(f.getName())) {
                continue;
            }
            try {
                Object v = decode(f.getType(), json.get(f.getName()));
                if (v != null) {
                    f.set(options, v);
                }
            } catch (ReflectiveOperationException | RuntimeException ex) {
                LOG.warn("Ignoring stored disguise option '{}'", f.getName(), ex);
            }
        }
        return options;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object decode(Class<?> type, com.google.gson.JsonElement element) {
        if (type == Boolean.class) {
            return element.getAsBoolean();
        }
        if (type == Integer.class) {
            return element.getAsInt();
        }
        if (type == Double.class) {
            return element.getAsDouble();
        }
        if (type == Component.class) {
            return GsonComponentSerializer.gson().deserialize(element.getAsString());
        }
        if (type.isEnum()) {
            return Enum.valueOf((Class<? extends Enum>) type, element.getAsString());
        }
        if (type == Key.class) {
            return Key.key(element.getAsString());
        }
        return null;
    }

    private static Field[] optionFields(Class<?> type) {
        return java.util.Arrays.stream(type.getDeclaredFields())
            .filter(f -> !Modifier.isStatic(f.getModifiers()) && !f.isSynthetic())
            .peek(f -> f.setAccessible(true))
            .toArray(Field[]::new);
    }
}
