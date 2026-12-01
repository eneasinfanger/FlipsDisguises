package ch.eneas.flipsdisguises.disguise.meta;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The oldest Minecraft server version on which a disguise option exists, e.g. {@code "1.21.5"}. On older servers the
 * option is not offered by the commands and is ignored if it still arrives through the API.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Since {
    String value();
}
