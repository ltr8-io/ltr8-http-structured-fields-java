package io.ltr8.http.structuredfields;

import io.ltr8.vectors.HubSuite;
import io.ltr8.vectors.HubSuite.Case;
import io.ltr8.vectors.HubSuite.Counts;
import io.ltr8.vectors.HubSuite.Format;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/**
 * The hub's conformance suite ({@code .suite/cases/}), every case judged through each entry point of this library: a
 * read through the parser of the case's options and, with none, through the type's own {@code parse}, whole, over a
 * range of a larger text, over a sequence that is no {@code String}, and over the text's UTF-8 octets, whole and as a
 * range; {@code tryParse} and {@code isValid}; and a value made by the public constructors and written.
 */
class HubVectorsTest {

    private static final Set<String> OPTIONS = Set.of("max_length", "min_length");
    private static final Set<String> WRITE_REASONS = Set.of("KEY", "INTEGER_RANGE", "DECIMAL_RANGE",
            "STRING_CHARACTER", "TOKEN", "DATE_RANGE", "DISPLAY_STRING_SCALAR");

    /** The three formats, each refusing with every reason of a read, each of which names an index, and of a write. */
    private static final Map<String, Format> FORMATS = formats();

    /** The capabilities this port lacks, as the hub's {@code docs/differences.md} declares them: none. */
    private static final Set<String> LACKS = Set.of();

    /** What the suite at {@code SUITE_PIN} comes to: the cases asked, and those skipped. It changes with the pin. */
    private static final Counts COUNTS = new Counts(8659, Map.of());

    // Text about a range, beyond ASCII and with a character of two UTF-16 units, so that a refusal's index is seen to
    // count from the start of the caller's buffer in its units, and no character outside the range is judged.
    private static final String BEFORE = "\u00e9\uD83D\uDE00,(";
    private static final String AFTER = "\u00e9;\"";

    private static Map<String, Format> formats() {
        Map<String, Boolean> reasons = new LinkedHashMap<>();
        for (StructuredFieldSyntaxException.Reason reason : StructuredFieldSyntaxException.Reason.values()) {
            reasons.put(reason.name(), true);
        }
        for (StructuredFieldValueException.Reason reason : StructuredFieldValueException.Reason.values()) {
            reasons.putIfAbsent(reason.name(), true);
        }
        if (!reasons.keySet().containsAll(WRITE_REASONS)) {
            throw new IllegalStateException("the writer's reasons are not the suite's");
        }
        Format format = new Format(OPTIONS, Map.copyOf(reasons), OPTIONS, Set.of("max_length"));
        return Map.of("list", format, "dictionary", format, "item", format);
    }

    @TestFactory
    List<DynamicTest> everyCaseOfTheHubsSuiteHolds() {
        return HubSuite.tests("ltr8-http-structured-fields", FORMATS, LACKS, COUNTS, HubVectorsTest::judge);
    }

    static List<String> judge(Case c) {
        return judge(c, Plant.NONE);
    }

    /** The case judged, with the library's answer changed as {@code plant} says, so that the reader is seen to fail it. */
    static List<String> judge(Case c, Plant plant) {
        if (c.value() != null) {
            return write(c, plant);
        }
        StructuredFieldParser.Builder<?> builder = builder(c.format());
        if (c.option("max_length") != null) {
            builder.maxLength(HubSuite.integer(c.option("max_length")));
        }
        if (c.option("min_length") != null) {
            builder.minLength(HubSuite.integer(c.option("min_length")));
        }
        StructuredFieldParser<?> parser;
        try {
            parser = builder.build();
        } catch (IllegalArgumentException e) {
            return c.refused() != null && c.refused().options() ? List.of()
                    : List.of("building the parser was refused: " + e.getMessage());
        }
        if (c.refused() != null && c.refused().options()) {
            return List.of("the parser was built, and the case refuses its options");
        }
        List<String> differences = new ArrayList<>();
        List<Read> reads = new ArrayList<>();
        if (c.octets() != null) {
            byte[] octets = c.octets();
            byte[] buffer = surrounded(octets);
            int from = BEFORE.getBytes(StandardCharsets.UTF_8).length;
            reads.add(new Read("parser.parse(byte[])", () -> parser.parse(octets, 0, octets.length), i -> i, plant));
            reads.add(new Read("parser.parse(byte[], from, to)",
                    () -> parser.parse(buffer, from, from + octets.length), i -> i - from, plant));
        } else {
            String text = c.input();
            String buffer = BEFORE + text + AFTER;
            int from = BEFORE.length();
            int to = from + text.length();
            reads.add(new Read("parser.parse", () -> parser.parse(text), i -> Case.codePoints(text, i), plant));
            reads.add(new Read("parser.parse(StringBuilder)", () -> parser.parse(new StringBuilder(text)),
                    i -> Case.codePoints(text, i), plant));
            reads.add(new Read("parser.parse(from, to)", () -> parser.parse(buffer, from, to),
                    i -> Case.codePoints(text, i - from), plant));
            if (c.options() == null) {
                reads.add(new Read(c.format() + ".parse", () -> staticParse(c.format(), text),
                        i -> Case.codePoints(text, i), plant));
            }
            if (!hasLoneSurrogate(text)) {
                byte[] octets = text.getBytes(StandardCharsets.UTF_8);
                byte[] surrounded = surrounded(octets);
                int octetsFrom = BEFORE.getBytes(StandardCharsets.UTF_8).length;
                Function<Integer, Integer> octetIndex = i -> codePointOfOctet(text, i);
                reads.add(new Read("parser.parse(byte[])", () -> parser.parse(octets, 0, octets.length),
                        octetIndex, plant));
                reads.add(new Read("parser.parse(byte[], from, to)",
                        () -> parser.parse(surrounded, octetsFrom, octetsFrom + octets.length),
                        i -> codePointOfOctet(text, i - octetsFrom), plant));
            }
            boolean accepts = c.accepted() != null;
            quiet("parser.tryParse", parser.tryParse(text), accepts, c, differences, plant);
            same("parser.isValid", parser.isValid(text), accepts, differences);
            if (c.options() == null) {
                quiet(c.format() + ".tryParse", staticTryParse(c.format(), text), accepts, c, differences, plant);
                same(c.format() + ".isValid", staticIsValid(c.format(), text), accepts, differences);
            }
        }
        for (Read read : reads) {
            read.judge(c, differences);
        }
        return differences;
    }

    /**
     * The index of the code point at the octet {@code octet} of {@code text}'s UTF-8, as the case states an index: the
     * octet must begin a character, or be the end.
     */
    private static int codePointOfOctet(String text, int octet) {
        int units = 0;
        int octets = 0;
        int codePoints = 0;
        while (octets < octet && units < text.length()) {
            int cp = text.codePointAt(units);
            units += Character.charCount(cp);
            octets += new String(Character.toChars(cp)).getBytes(StandardCharsets.UTF_8).length;
            codePoints++;
        }
        if (octets != octet) {
            throw new IllegalArgumentException("the octet index " + octet + " is inside a character or past the end");
        }
        return codePoints;
    }

    private static byte[] surrounded(byte[] octets) {
        byte[] before = BEFORE.getBytes(StandardCharsets.UTF_8);
        byte[] after = AFTER.getBytes(StandardCharsets.UTF_8);
        byte[] buffer = new byte[before.length + octets.length + after.length];
        System.arraycopy(before, 0, buffer, 0, before.length);
        System.arraycopy(octets, 0, buffer, before.length, octets.length);
        System.arraycopy(after, 0, buffer, before.length + octets.length, after.length);
        return buffer;
    }

    private static boolean hasLoneSurrogate(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isHighSurrogate(c) && i + 1 < text.length() && Character.isLowSurrogate(text.charAt(i + 1))) {
                i++;
            } else if (Character.isSurrogate(c)) {
                return true;
            }
        }
        return false;
    }

    private static List<String> write(Case c, Plant plant) {
        Object made;
        try {
            made = CaseValues.make(c.format(), c.value());
        } catch (StructuredFieldValueException e) {
            return c.refused() != null ? List.of() : List.of("making the value was refused for " + e.reason()
                    + ", expected the text " + HubSuite.describe(c.written()));
        }
        String written = plant.written(made.toString());
        if (c.refused() != null) {
            return List.of("the value was made and written as " + HubSuite.describe(written) + ", expected "
                    + HubSuite.expected(c.refused()));
        }
        return written.equals(c.written()) ? List.of() : List.of(HubSuite.differs("toString", c.written(), written));
    }

    private static StructuredFieldParser.Builder<?> builder(String format) {
        return switch (format) {
            case "list" -> SfList.parser();
            case "dictionary" -> SfDictionary.parser();
            default -> SfItem.parser();
        };
    }

    private static Object staticParse(String format, String text) {
        return switch (format) {
            case "list" -> SfList.parse(text);
            case "dictionary" -> SfDictionary.parse(text);
            default -> SfItem.parse(text);
        };
    }

    private static Optional<?> staticTryParse(String format, String text) {
        return switch (format) {
            case "list" -> SfList.tryParse(text);
            case "dictionary" -> SfDictionary.tryParse(text);
            default -> SfItem.tryParse(text);
        };
    }

    private static boolean staticIsValid(String format, String text) {
        return switch (format) {
            case "list" -> SfList.isValid(text);
            case "dictionary" -> SfDictionary.isValid(text);
            default -> SfItem.isValid(text);
        };
    }

    /** One entry point that throws its refusals, and the case's code-point index of an index it gives. */
    private record Read(String name, Supplier<Object> call, Function<Integer, Integer> index, Plant plant) {

        void judge(Case c, List<String> differences) {
            Object answered;
            try {
                answered = plant.verdict(call);
            } catch (StructuredFieldSyntaxException syntax) {
                syntax(syntax, c, differences);
                return;
            } catch (StructuredFieldConstraintException constraint) {
                if (c.refused() == null || c.refused().constraint() == null
                        || !plant.constraint(named(constraint.constraint(), c.refused().constraint()))) {
                    differences.add(name + " refused the constraint " + constraint.constraint() + ", expected "
                            + answer(c));
                }
                return;
            } catch (RuntimeException e) {
                differences.add(name + " raised " + e + ", expected " + answer(c));
                return;
            }
            if (c.accepted() == null) {
                differences.add(name + " accepted " + HubSuite.describe(answered.toString()) + ", expected "
                        + answer(c));
            } else {
                value(name, answered, c, differences, plant);
            }
        }

        private void syntax(StructuredFieldSyntaxException syntax, Case c, List<String> differences) {
            HubSuite.Refusal expected = c.refused();
            String reason = plant.reason(syntax.reason().name());
            Integer at;
            try {
                at = plant.index(index.apply(syntax.index()));
            } catch (IllegalArgumentException e) {
                differences.add(name + " refused " + syntax.reason() + " at " + syntax.index() + ", " + e.getMessage());
                return;
            }
            if (expected == null || !reason.equals(expected.reason()) || !Objects.equals(at, expected.index())) {
                differences.add(name + " refused " + reason + " at " + at + ", expected " + answer(c));
            }
        }
    }

    /**
     * The value read is the case's, whole; it writes the case's text; and that text, read again with no bound but the
     * greatest, is the same value.
     */
    private static void value(String name, Object read, Case c, List<String> differences, Plant plant) {
        Object stated = plant.value(CaseValues.state(read));
        if (!stated.equals(c.accepted())) {
            differences.add(HubSuite.differs(name + " read", c.accepted(), stated));
        }
        String written = plant.written(read.toString());
        if (!written.equals(c.written())) {
            differences.add(HubSuite.differs(name + " wrote", c.written(), written));
            return;
        }
        Object again = builder(c.format()).maxLength(StructuredFieldParser.GREATEST_MAX_LENGTH).build()
                .tryParse(written).orElse(null);
        if (!read.equals(again)) {
            differences.add(name + ": the written text reads to " + again);
        }
    }

    private static String answer(Case c) {
        return c.accepted() != null ? "the text " + HubSuite.describe(c.written()) : HubSuite.expected(c.refused());
    }

    /** Whether the constraint is named as the case's option is, in Java's casing for a constant. */
    private static boolean named(StructuredFieldConstraintException.Constraint constraint, String option) {
        return constraint.name().equals(option.toUpperCase(Locale.ROOT));
    }

    private static void quiet(String name, Optional<?> read, boolean accepts, Case c, List<String> differences,
            Plant plant) {
        if (read.isPresent() != accepts) {
            differences.add(name + (accepts ? " refused" : " accepted") + ", expected " + answer(c));
        } else if (accepts) {
            value(name, read.get(), c, differences, plant);
        }
    }

    private static void same(String name, boolean answered, boolean expected, List<String> differences) {
        if (answered != expected) {
            differences.add(name + " answered " + answered);
        }
    }

    /**
     * A wrong answer planted in the library's: its verdict turned, its reason, its index or its constraint changed, the
     * first or the last pair of its value changed, or its written text changed. {@link #NONE} plants nothing.
     */
    record Plant(String kind) {

        static final Plant NONE = new Plant("none");

        Object verdict(Supplier<Object> call) {
            if (!kind.equals("verdict")) {
                return call.get();
            }
            try {
                call.get();
            } catch (StructuredFieldParserException refused) {
                return SfItem.of(new SfInteger(0));
            }
            throw new StructuredFieldSyntaxException(StructuredFieldSyntaxException.Reason.BARE_ITEM, 0);
        }

        String reason(String reason) {
            return kind.equals("reason") ? (reason.equals("KEY") ? "BARE_ITEM" : "KEY") : reason;
        }

        Integer index(Integer index) {
            return kind.equals("index") ? Integer.valueOf(index + 1) : index;
        }

        boolean constraint(boolean named) {
            return kind.equals("constraint") ? !named : named;
        }

        String written(String written) {
            return kind.equals("written") ? written + " " : written;
        }

        Object value(Object stated) {
            if (!kind.startsWith("value-") || !(stated instanceof List<?> members) || members.isEmpty()) {
                return stated;
            }
            List<Object> changed = new ArrayList<>(members);
            int at = kind.equals("value-first") ? 0 : changed.size() - 1;
            changed.set(at, Map.of("changed", changed.get(at)));
            return changed;
        }
    }

    /**
     * Each kind of wrong answer, planted in one case through the function that runs the suite, fails it: in that
     * case's file and in the whole. Every other case is answered as passing, so that nothing else fails, and the case
     * planted in is first seen to pass with nothing planted.
     */
    @TestFactory
    List<DynamicTest> eachPlantedWrongAnswerFailsTheSuite() {
        Map<String, String> plants = new LinkedHashMap<>();
        plants.put("verdict", "httpwg-binary.1.basic-binary");
        plants.put("verdict ", "httpwg-binary.3.padding-at-beginning");
        plants.put("reason", "httpwg-binary.3.padding-at-beginning");
        plants.put("index", "httpwg-binary.3.padding-at-beginning");
        plants.put("constraint", "choice-length-limit.set.1.2");
        plants.put("value-first", "httpwg-list.1.basic-list");
        plants.put("value-last", "httpwg-list.1.basic-list");
        plants.put("written", "httpwg-binary.1.basic-binary");
        plants.put("written ", "writes.bare.1");
        List<DynamicTest> tests = new ArrayList<>();
        for (Map.Entry<String, String> each : plants.entrySet()) {
            Plant plant = new Plant(each.getKey().strip());
            String id = each.getValue();
            tests.add(DynamicTest.dynamicTest(each.getKey().strip() + " in " + id, () -> {
                boolean[] seen = {false};
                List<DynamicTest> clean = HubSuite.tests("ltr8-http-structured-fields", FORMATS, LACKS, COUNTS,
                        c -> c.id().equals(id) && (seen[0] = true) ? judge(c) : List.of());
                assertEquals(0, failed(clean), "nothing planted");
                assertTrue(seen[0], id + " is no case of the suite");
                List<DynamicTest> planted = HubSuite.tests("ltr8-http-structured-fields", FORMATS, LACKS, COUNTS,
                        c -> c.id().equals(id) ? judge(c, plant) : List.of());
                assertEquals(2, failed(planted), "its file and the whole fail");
            }));
        }
        return tests;
    }

    private static long failed(List<DynamicTest> tests) {
        return tests.stream().filter(test -> {
            try {
                test.getExecutable().execute();
                return false;
            } catch (Throwable failed) {
                return true;
            }
        }).count();
    }
}
