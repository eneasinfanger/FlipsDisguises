package ch.eneas.flipsdisguises.compat;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Reads the members a compiled class refers to (method and field references in its constant pool) straight from the
 * class file, so no bytecode library or JDK tool is needed.
 */
final class ClassFileRefs {

    enum Kind { METHOD, INTERFACE_METHOD, FIELD }

    /** @param owner internal class name, e.g. {@code org/bukkit/entity/Player} */
    record Ref(Kind kind, String owner, String name, String descriptor) implements Comparable<Ref> {
        @Override
        public int compareTo(Ref o) {
            return toString().compareTo(o.toString());
        }

        @Override
        public String toString() {
            return owner + "." + name + (kind == Kind.FIELD ? "" : descriptor) + " [" + kind + "]";
        }
    }

    private ClassFileRefs() {
    }

    /** Every reference to a class whose name starts with one of {@code ownerPrefixes}, over all classes below {@code dir}. */
    static Set<Ref> readDirectory(Path dir, List<String> ownerPrefixes) {
        Set<Ref> out = new TreeSet<>();
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path p : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".class"))::iterator) {
                for (Ref ref : read(Files.readAllBytes(p))) {
                    if (ownerPrefixes.stream().anyMatch(ref.owner()::startsWith)) {
                        out.add(ref);
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out;
    }

    static List<Ref> read(byte[] classFile) {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(classFile))) {
            if (in.readInt() != 0xCAFEBABE) {
                throw new IllegalArgumentException("not a class file");
            }
            in.readUnsignedShort(); // minor
            in.readUnsignedShort(); // major
            int count = in.readUnsignedShort();
            String[] utf8 = new String[count];
            int[] classNameIdx = new int[count];
            int[] natName = new int[count];
            int[] natDesc = new int[count];
            int[][] memberRefs = new int[count][];
            byte[] tags = new byte[count];
            for (int i = 1; i < count; i++) {
                int tag = in.readUnsignedByte();
                tags[i] = (byte) tag;
                switch (tag) {
                    case 1 -> utf8[i] = in.readUTF();
                    case 3, 4 -> in.readInt();
                    case 5, 6 -> {
                        in.readLong();
                        i++; // long and double take two slots
                    }
                    case 7 -> classNameIdx[i] = in.readUnsignedShort();
                    case 8, 16, 19, 20 -> in.readUnsignedShort();
                    case 9, 10, 11 -> memberRefs[i] = new int[] {in.readUnsignedShort(), in.readUnsignedShort()};
                    case 12 -> {
                        natName[i] = in.readUnsignedShort();
                        natDesc[i] = in.readUnsignedShort();
                    }
                    case 15 -> {
                        in.readUnsignedByte();
                        in.readUnsignedShort();
                    }
                    case 17, 18 -> {
                        in.readUnsignedShort();
                        in.readUnsignedShort();
                    }
                    default -> throw new IllegalArgumentException("unknown constant pool tag " + tag);
                }
            }
            List<Ref> refs = new ArrayList<>();
            for (int i = 1; i < count; i++) {
                if (memberRefs[i] == null) {
                    continue;
                }
                String owner = utf8[classNameIdx[memberRefs[i][0]]];
                int nat = memberRefs[i][1];
                if (owner.startsWith("[")) {
                    continue; // array types (e.g. clone()) are never API members
                }
                Kind kind = switch (tags[i]) {
                    case 9 -> Kind.FIELD;
                    case 10 -> Kind.METHOD;
                    default -> Kind.INTERFACE_METHOD;
                };
                refs.add(new Ref(kind, owner, utf8[natName[nat]], utf8[natDesc[nat]]));
            }
            return refs;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
