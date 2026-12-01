package ch.eneas.flipsdisguises.command.args;

import ch.eneas.flipsdisguises.disguise.meta.VariantKeys;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class VariantArgument {
    public static class CowVariant extends KeyChoiceArgument {
        public CowVariant(String nodeName) {
            super(nodeName, VariantKeys.COW);
        }
    }

    public static class CatVariant extends KeyChoiceArgument {
        public CatVariant(String nodeName) {
            super(nodeName, VariantKeys.CAT);
        }
    }

    public static class FrogVariant extends KeyChoiceArgument {
        public FrogVariant(String nodeName) {
            super(nodeName, VariantKeys.FROG);
        }
    }

    public static class PigVariant extends KeyChoiceArgument {
        public PigVariant(String nodeName) {
            super(nodeName, VariantKeys.PIG);
        }
    }

    public static class ChickenVariant extends KeyChoiceArgument {
        public ChickenVariant(String nodeName) {
            super(nodeName, VariantKeys.CHICKEN);
        }
    }

    public static class WolfVariant extends KeyChoiceArgument {
        public WolfVariant(String nodeName) {
            super(nodeName, VariantKeys.WOLF);
        }
    }
}
