package io.ltr8.http.structuredfields;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * The library's reading against an oracle written here from the steps of RFC 9651 §4.2 alone, over texts generated
 * and mutated from a fixed seed: the two agree on every text's verdict and, where it is a field, on its value. The
 * oracle shares no code with the library, and answers in the suite's shape, which {@link CaseValues#state} gives of the
 * library's value.
 */
class OracleTest {

    private static final String[] TYPES = {"list", "dictionary", "item"};

    /** Characters each rule of §4.2 turns on, and a few that none admits. */
    private static final String ALPHABET = " \t,;=()\"\\:?@%*-._/!~+0123456789abcdefzAZ=\u007f\u0000\u00e9";

    private final Random random = new Random(9651);

    @Test
    void theLibraryAndTheOracleAgreeOnEveryTextGeneratedAndMutated() {
        int accepted = 0;
        int refused = 0;
        List<String> differences = new ArrayList<>();
        for (int i = 0; i < 40_000; i++) {
            String type = TYPES[random.nextInt(TYPES.length)];
            String text = switch (random.nextInt(4)) {
                case 0 -> field(type);
                case 1, 2 -> mutated(field(type));
                default -> drawn();
            };
            Object expected = Oracle.read(text, type);
            Object answered = library(text, type);
            if (!expected.equals(answered)) {
                differences.add(type + " " + HubSuiteText.quote(text) + ": the library " + answered + ", the oracle "
                        + expected);
                if (differences.size() > 20) {
                    break;
                }
            }
            if (expected == Oracle.REFUSED) {
                refused++;
            } else {
                accepted++;
            }
        }
        assertEquals(List.of(), differences);
        assertTrue(accepted > 10_000 && refused > 10_000, accepted + " accepted, " + refused + " refused");
    }

    private static Object library(String text, String type) {
        try {
            return CaseValues.state(switch (type) {
                case "list" -> SfList.parse(text);
                case "dictionary" -> SfDictionary.parse(text);
                default -> SfItem.parse(text);
            });
        } catch (StructuredFieldSyntaxException e) {
            return Oracle.REFUSED;
        }
    }

    /** A field of the type, as a text a sender might send: canonical, with optional whitespace added where §4.2 skips it. */
    private String field(String type) {
        StringBuilder out = new StringBuilder(spaces());
        int members = type.equals("item") ? 1 : random.nextInt(4);
        for (int m = 0; m < members; m++) {
            if (m > 0) {
                out.append(ows()).append(',').append(ows());
            }
            if (type.equals("dictionary")) {
                out.append(key());
                if (random.nextInt(4) == 0) {
                    out.append(parameters());
                    continue;
                }
                out.append('=');
            }
            out.append(type.equals("item") || random.nextInt(3) > 0 ? item() : innerList());
        }
        return out.append(spaces()).toString();
    }

    private String innerList() {
        StringBuilder out = new StringBuilder("(").append(spaces());
        for (int i = random.nextInt(4); i > 0; i--) {
            out.append(item()).append(i > 1 ? " " + spaces() : spaces());
        }
        return out.append(')').append(parameters()).toString();
    }

    private String item() {
        return bareItem() + parameters();
    }

    private String parameters() {
        StringBuilder out = new StringBuilder();
        for (int i = random.nextInt(3); i > 0; i--) {
            out.append(';').append(spaces()).append(key());
            if (random.nextBoolean()) {
                out.append('=').append(bareItem());
            }
        }
        return out.toString();
    }

    private String bareItem() {
        return switch (random.nextInt(8)) {
            case 0 -> (random.nextBoolean() ? "-" : "") + digits(random.nextInt(1, 17));
            case 1 -> (random.nextBoolean() ? "-" : "") + digits(random.nextInt(1, 14)) + "." + digits(random.nextInt(0, 5));
            case 2 -> "\"" + drawn("ab \\\"\\\\~!", random.nextInt(6)) + "\"";
            case 3 -> drawn("aZ*", 1) + drawn("aZ09!#$%&'*+-.^_`|~:/", random.nextInt(5));
            case 4 -> ":" + Base64.getEncoder().encodeToString(octets()).replace("=", random.nextBoolean() ? "=" : "")
                    + ":";
            case 5 -> "?" + drawn("01", 1);
            case 6 -> "@" + (random.nextBoolean() ? "-" : "") + digits(random.nextInt(1, 17));
            default -> "%\"" + drawn("ab %\"~", random.nextInt(4)).replace("%", "%" + drawn("0123456789abcdefA", 1)
                    + drawn("0123456789abcdef", 1)).replace("\"", "%22") + "\"";
        };
    }

    private byte[] octets() {
        byte[] octets = new byte[random.nextInt(6)];
        random.nextBytes(octets);
        return octets;
    }

    private String key() {
        return drawn("az*", 1) + drawn("az09_-.*", random.nextInt(3));
    }

    private String digits(int count) {
        return drawn("0123456789", count);
    }

    private String spaces() {
        return random.nextInt(4) == 0 ? " ".repeat(random.nextInt(1, 3)) : "";
    }

    private String ows() {
        return random.nextInt(4) == 0 ? drawn(" \t", random.nextInt(1, 3)) : "";
    }

    private String drawn() {
        return drawn(ALPHABET, random.nextInt(12));
    }

    private String drawn(String from, int length) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < length; i++) {
            out.append(from.charAt(random.nextInt(from.length())));
        }
        return out.toString();
    }

    /** The text with one to three characters inserted, deleted or replaced, each drawn from {@link #ALPHABET}. */
    private String mutated(String text) {
        StringBuilder out = new StringBuilder(text);
        for (int i = random.nextInt(1, 4); i > 0; i--) {
            int at = random.nextInt(out.length() + 1);
            char c = ALPHABET.charAt(random.nextInt(ALPHABET.length()));
            switch (random.nextInt(3)) {
                case 0 -> out.insert(at, c);
                case 1 -> {
                    if (at < out.length()) {
                        out.deleteCharAt(at);
                    }
                }
                default -> {
                    if (at < out.length()) {
                        out.setCharAt(at, c);
                    }
                }
            }
        }
        return out.toString();
    }

    /** A text written so that a failure names it without a control character in the report. */
    private static final class HubSuiteText {

        static String quote(String text) {
            StringBuilder out = new StringBuilder("\"");
            for (char c : text.toCharArray()) {
                out.append(c >= 0x20 && c < 0x7F ? String.valueOf(c) : String.format("\\u%04x", (int) c));
            }
            return out.append('"').toString();
        }
    }

    /**
     * RFC 9651 §4.2, step by step, answering the suite's shape of the value or {@link #REFUSED}. Its bounds are the
     * RFC's: 15 digits of an Integer and of a Date, 12 before a Decimal's point and 3 after it.
     */
    private static final class Oracle {

        static final Object REFUSED = new Object() {
            @Override
            public String toString() {
                return "refused";
            }
        };

        private static final class Fail extends RuntimeException {
            Fail() {
                super(null, null, false, false);
            }
        }

        private final String input;
        private int at;

        private Oracle(String input) {
            this.input = input;
        }

        static Object read(String text, String type) {
            for (int i = 0; i < text.length(); i++) {
                if (text.charAt(i) > 0x7F) {
                    return REFUSED;
                }
            }
            Oracle oracle = new Oracle(text);
            try {
                oracle.discardSp();
                Object output = switch (type) {
                    case "list" -> oracle.list();
                    case "dictionary" -> oracle.dictionary();
                    default -> oracle.item();
                };
                oracle.discardSp();
                return oracle.empty() ? output : REFUSED;
            } catch (Fail fail) {
                return REFUSED;
            }
        }

        private boolean empty() {
            return at >= input.length();
        }

        private char peek() {
            return input.charAt(at);
        }

        private char consume() {
            if (empty()) {
                throw new Fail();
            }
            return input.charAt(at++);
        }

        private void discardSp() {
            while (!empty() && peek() == ' ') {
                at++;
            }
        }

        private void discardOws() {
            while (!empty() && (peek() == ' ' || peek() == '\t')) {
                at++;
            }
        }

        /** §4.2.1. */
        private List<Object> list() {
            List<Object> members = new ArrayList<>();
            while (!empty()) {
                members.add(itemOrInnerList());
                discardOws();
                if (empty()) {
                    return members;
                }
                if (consume() != ',') {
                    throw new Fail();
                }
                discardOws();
                if (empty()) {
                    throw new Fail();
                }
            }
            return members;
        }

        private Object itemOrInnerList() {
            return !empty() && peek() == '(' ? innerList() : item();
        }

        /** §4.2.1.2. */
        private Map<String, Object> innerList() {
            consume();
            List<Object> items = new ArrayList<>();
            while (!empty()) {
                discardSp();
                if (!empty() && peek() == ')') {
                    consume();
                    Map<String, Object> inner = new LinkedHashMap<>();
                    inner.put("inner_list", items);
                    inner.put("parameters", parameters());
                    return inner;
                }
                items.add(item());
                if (empty() || (peek() != ' ' && peek() != ')')) {
                    throw new Fail();
                }
            }
            throw new Fail();
        }

        /** §4.2.2: a key given again keeps its first place and takes the later value. */
        private List<Object> dictionary() {
            LinkedHashMap<String, Object> members = new LinkedHashMap<>();
            while (!empty()) {
                String key = key();
                Object member;
                if (!empty() && peek() == '=') {
                    consume();
                    member = itemOrInnerList();
                } else {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("bare_item", Map.of("boolean", true));
                    item.put("parameters", parameters());
                    member = item;
                }
                members.put(key, member);
                discardOws();
                if (empty()) {
                    break;
                }
                if (consume() != ',') {
                    throw new Fail();
                }
                discardOws();
                if (empty()) {
                    throw new Fail();
                }
            }
            return pairs(members);
        }

        /** §4.2.3. */
        private Map<String, Object> item() {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("bare_item", bareItem());
            item.put("parameters", parameters());
            return item;
        }

        /** §4.2.3.2. */
        private List<Object> parameters() {
            LinkedHashMap<String, Object> parameters = new LinkedHashMap<>();
            while (!empty() && peek() == ';') {
                consume();
                discardSp();
                String key = key();
                Object value = Map.of("boolean", true);
                if (!empty() && peek() == '=') {
                    consume();
                    value = bareItem();
                }
                parameters.put(key, value);
            }
            return pairs(parameters);
        }

        private static List<Object> pairs(LinkedHashMap<String, Object> map) {
            List<Object> pairs = new ArrayList<>();
            map.forEach((key, value) -> {
                Map<String, Object> pair = new LinkedHashMap<>();
                pair.put("key", key);
                pair.put("value", value);
                pairs.add(pair);
            });
            return pairs;
        }

        /** §4.2.3.3. */
        private String key() {
            if (empty() || !(lcalpha(peek()) || peek() == '*')) {
                throw new Fail();
            }
            StringBuilder key = new StringBuilder();
            while (!empty() && (lcalpha(peek()) || digit(peek()) || "_-.*".indexOf(peek()) >= 0)) {
                key.append(consume());
            }
            return key.toString();
        }

        /** §4.2.3.1. */
        private Map<String, Object> bareItem() {
            if (empty()) {
                throw new Fail();
            }
            char c = peek();
            if (c == '-' || digit(c)) {
                return number();
            }
            if (c == '"') {
                return Map.of("string", string());
            }
            if (alpha(c) || c == '*') {
                return Map.of("token", token());
            }
            if (c == ':') {
                return Map.of("byte_sequence", byteSequence());
            }
            if (c == '?') {
                consume();
                char b = consume();
                if (b != '0' && b != '1') {
                    throw new Fail();
                }
                return Map.of("boolean", b == '1');
            }
            if (c == '@') {
                consume();
                Map<String, Object> number = number();
                if (!number.containsKey("integer")) {
                    throw new Fail();
                }
                return Map.of("date", number.get("integer"));
            }
            if (c == '%') {
                return Map.of("display_string", displayString());
            }
            throw new Fail();
        }

        /** §4.2.4. */
        private Map<String, Object> number() {
            boolean decimal = false;
            String sign = "";
            if (!empty() && peek() == '-') {
                consume();
                sign = "-";
            }
            if (empty() || !digit(peek())) {
                throw new Fail();
            }
            StringBuilder number = new StringBuilder();
            while (!empty()) {
                char c = peek();
                if (digit(c)) {
                    number.append(consume());
                } else if (!decimal && c == '.') {
                    if (number.length() > 12) {
                        throw new Fail();
                    }
                    number.append(consume());
                    decimal = true;
                } else {
                    break;
                }
                if (!decimal && number.length() > 15 || decimal && number.length() > 16) {
                    throw new Fail();
                }
            }
            if (!decimal) {
                return Map.of("integer", Long.toString(Long.parseLong(sign + number)));
            }
            int point = number.indexOf(".");
            if (point == number.length() - 1 || number.length() - point - 1 > 3) {
                throw new Fail();
            }
            return Map.of("decimal", CaseValues.shortest(new BigDecimal(sign + number)));
        }

        /** §4.2.5. */
        private String string() {
            consume();
            StringBuilder out = new StringBuilder();
            while (!empty()) {
                char c = consume();
                if (c == '\\') {
                    char next = consume();
                    if (next != '"' && next != '\\') {
                        throw new Fail();
                    }
                    out.append(next);
                } else if (c == '"') {
                    return out.toString();
                } else if (c < 0x20 || c > 0x7E) {
                    throw new Fail();
                } else {
                    out.append(c);
                }
            }
            throw new Fail();
        }

        /** §4.2.6. */
        private String token() {
            StringBuilder out = new StringBuilder();
            out.append(consume());
            while (!empty() && (tchar(peek()) || peek() == ':' || peek() == '/')) {
                out.append(consume());
            }
            return out.toString();
        }

        /**
         * §4.2.7, with padding synthesized where it is missing or short, as the RFC says a parser should not fail for
         * its absence, and pad bits that are not zero not judged, as the JDK's decoder does not judge them. A {@code =}
         * where no padding belongs, or past what completes the quantum, is refused: the working group's tests
         * {@code padding-at-beginning}, {@code padding-in-middle} and {@code extra-padding} refuse it.
         */
        private String byteSequence() {
            consume();
            int close = input.indexOf(':', at);
            if (close < 0) {
                throw new Fail();
            }
            String content = input.substring(at, close);
            at = close + 1;
            for (char c : content.toCharArray()) {
                if (!alpha(c) && !digit(c) && c != '+' && c != '/' && c != '=') {
                    throw new Fail();
                }
            }
            String unpadded = content.replaceFirst("=+$", "");
            if (unpadded.indexOf('=') >= 0 || unpadded.length() % 4 == 1) {
                throw new Fail();
            }
            int padding = content.length() - unpadded.length();
            if (padding > 0 && (unpadded.length() % 4 == 0 || padding > 4 - unpadded.length() % 4)) {
                throw new Fail();
            }
            try {
                return HexFormat.of().formatHex(Base64.getDecoder().decode(unpadded));
            } catch (IllegalArgumentException e) {
                throw new Fail();
            }
        }

        /** §4.2.10. */
        private String displayString() {
            consume();
            if (empty() || consume() != '"') {
                throw new Fail();
            }
            ByteBuffer octets = ByteBuffer.allocate(input.length());
            while (!empty()) {
                char c = consume();
                if (c == '%') {
                    char high = consume();
                    char low = consume();
                    if (!lowerHex(high) || !lowerHex(low)) {
                        throw new Fail();
                    }
                    octets.put((byte) Integer.parseInt("" + high + low, 16));
                } else if (c == '"') {
                    octets.flip();
                    try {
                        return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(octets).toString();
                    } catch (CharacterCodingException e) {
                        throw new Fail();
                    }
                } else if (c < 0x20 || c > 0x7E) {
                    throw new Fail();
                } else {
                    octets.put((byte) c);
                }
            }
            throw new Fail();
        }

        private static boolean digit(char c) {
            return c >= '0' && c <= '9';
        }

        private static boolean lcalpha(char c) {
            return c >= 'a' && c <= 'z';
        }

        private static boolean alpha(char c) {
            return lcalpha(c) || c >= 'A' && c <= 'Z';
        }

        private static boolean lowerHex(char c) {
            return digit(c) || c >= 'a' && c <= 'f';
        }

        /** RFC 9110 §5.6.2. */
        private static boolean tchar(char c) {
            return alpha(c) || digit(c) || "!#$%&'*+-.^_`|~".indexOf(c) >= 0;
        }
    }
}
