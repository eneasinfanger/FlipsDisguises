package ch.eneas.flipsdisguises.command.args;

import ch.eneas.flipsdisguises.disguise.meta.VariantKeys;

public class VillagerProfessionArgument extends KeyChoiceArgument {
    public VillagerProfessionArgument(String nodeName) {
        super(nodeName, VariantKeys.VILLAGER_PROFESSION);
    }
}
