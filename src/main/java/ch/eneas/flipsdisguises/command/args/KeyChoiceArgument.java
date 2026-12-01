package ch.eneas.flipsdisguises.command.args;

import dev.jorel.commandapi.arguments.ArgumentSuggestions;
import dev.jorel.commandapi.arguments.CustomArgument;
import dev.jorel.commandapi.arguments.NamespacedKeyArgument;
import net.kyori.adventure.key.Key;
import org.bukkit.NamespacedKey;

import java.util.List;

/** A namespaced key restricted to a fixed list, suggested and validated without touching any server registry. */
public class KeyChoiceArgument extends CustomArgument<Key, NamespacedKey> {
    public KeyChoiceArgument(String nodeName, List<Key> choices) {
        super(new NamespacedKeyArgument(nodeName), info -> {
            NamespacedKey in = info.currentInput();
            Key key = Key.key(in.getNamespace(), in.getKey());
            if (!choices.contains(key)) {
                throw CustomArgumentException.fromString("'" + in + "' is not a valid value! Possible values are:\n - "
                    + String.join("\n - ", format(choices)));
            }
            return key;
        });
        replaceSuggestions(ArgumentSuggestions.strings(format(choices)));
    }

    private static List<String> format(List<Key> choices) {
        return choices.stream().map(Key::asString).toList();
    }
}
