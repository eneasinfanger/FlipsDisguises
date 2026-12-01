package ch.eneas.flipsdisguises.command.args;

import ch.eneas.flipsdisguises.disguise.meta.VariantKeys;

public class VillagerTypeArgument extends KeyChoiceArgument {
    public VillagerTypeArgument(String nodeName) {
        super(nodeName, VariantKeys.VILLAGER_TYPE);
    }
}
