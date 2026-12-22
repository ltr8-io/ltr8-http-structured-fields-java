package io.ltr8.http.structuredfields;

import static io.ltr8.http.structuredfields.Rfc9651.charAt;
import static io.ltr8.http.structuredfields.Rfc9651.isAlpha;
import static io.ltr8.http.structuredfields.Rfc9651.isBase64Char;
import static io.ltr8.http.structuredfields.Rfc9651.isDigit;
import static io.ltr8.http.structuredfields.Rfc9651.isKeyChar;
import static io.ltr8.http.structuredfields.Rfc9651.isLcalpha;
import static io.ltr8.http.structuredfields.Rfc9651.isLowerHex;
import static io.ltr8.http.structuredfields.Rfc9651.isPrintable;
import static io.ltr8.http.structuredfields.Rfc9651.isTokenChar;

import io.ltr8.http.structuredfields.Imports.Mapped;
import io.ltr8.http.structuredfields.StructuredFieldSyntaxException.Reason;
import io.ltr8.unicode.units.Utf8;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * RFC 9651 §4.2, the parsing algorithms, each step as the RFC states it, over {@code [from, to)} of a text: where the
 * RFC consumes a character of {@code input_string}, this moves {@link #at} past it. Each read of a type is a method of
 * the section's name, and each "fail parsing" is a {@link #fail} with the reason that names the step.
 *
 * <p>An Integer's and a Decimal's digits are ltr8-number's to read, a Date's seconds ltr8-datetime's and a Byte
 * Sequence's base64 ltr8-bytes', each under the settings {@link Imports} holds: this finds where each begins, hands it
 * the range the hub's suite names, and maps its refusal to a reason and an index of its own.
 *
 * <p>Each character is read a bounded number of times: a number's run is scanned, searched for its point and read; a
 * Byte Sequence's and a Display String's content once to find its end and once to decode; and the text once more,
 * from the start, where a step fails, to find a character beyond US-ASCII. So a read is linear in the text. An Inner
 * List holds Items alone, so the reads nest two deep at most, and no text deepens the stack.
 */
final class Reader {

    private final CharSequence text;
    private final int from;
    private final int to;
    private int at;

    private Reader(CharSequence text, int from, int to) {
        this.text = text;
        this.from = from;
        this.to = to;
        this.at = from;
    }

    /**
     * §4.2: the field {@code text} holds over {@code [from, to)}, of {@code type}.
     *
     * @throws Refused where parsing fails
     */
    static Object read(CharSequence text, int from, int to, FieldType type) {
        Reader reader = new Reader(text, from, to);
        // Step 1, the text into ASCII, is judged where a step fails: every character an accepted text holds is
        // ASCII, so a text beyond it always fails, and is refused for that whatever step fails (fail).
        reader.discardSpaces();
        Object output = switch (type) {
            case LIST -> reader.list();
            case DICTIONARY -> reader.dictionary();
            case ITEM -> reader.item();
        };
        reader.discardSpaces();
        if (reader.at < to) {
            throw reader.fail(Reason.TRAILING_TEXT, reader.at);
        }
        return output;
    }

    /** §4.2.1. */
    private SfList list() {
        List<Member> members = new ArrayList<>();
        while (at < to) {
            members.add(itemOrInnerList());
            separator();
        }
        return new SfList(members);
    }

    /**
     * §4.2.1's and §4.2.2's steps after a member: OWS, then the end, which ends the members, or a {@code ,}, OWS and
     * more of the text.
     */
    private void separator() {
        discardOws();
        if (at == to) {
            return;
        }
        if (charAt(text, at) != ',') {
            throw fail(Reason.SEPARATOR, at);
        }
        at++;
        discardOws();
        if (at == to) {
            throw fail(Reason.TRAILING_COMMA, at);
        }
    }

    /** §4.2.1.1. */
    private Member itemOrInnerList() {
        return at < to && charAt(text, at) == '(' ? innerList() : item();
    }

    /**
     * §4.2.1.2. Where the text ends, after the {@code (}, a space or an Item, the list has no {@code )}: the RFC fails
     * at its last step, and in Parsing an Item where the end follows a space; either is {@code INNER_LIST_UNCLOSED}
     * here, at the end.
     */
    private InnerList innerList() {
        at++;
        List<SfItem> items = new ArrayList<>();
        while (true) {
            discardSpaces();
            if (at == to) {
                throw fail(Reason.INNER_LIST_UNCLOSED, to);
            }
            if (charAt(text, at) == ')') {
                at++;
                return new InnerList(items, parameters());
            }
            items.add(item());
            if (at < to && charAt(text, at) != ' ' && charAt(text, at) != ')') {
                throw fail(Reason.INNER_LIST_SEPARATOR, at);
            }
        }
    }

    /** §4.2.2: a key given twice keeps its first place and its last value, as {@code LinkedHashMap.put} does. */
    private SfDictionary dictionary() {
        LinkedHashMap<String, Member> dictionary = new LinkedHashMap<>();
        while (at < to) {
            String key = key();
            Member member;
            if (at < to && charAt(text, at) == '=') {
                at++;
                member = itemOrInnerList();
            } else {
                member = new SfItem(SfBoolean.TRUE, parameters());
            }
            dictionary.put(key, member);
            separator();
        }
        return new SfDictionary(dictionary);
    }

    /** §4.2.3. */
    private SfItem item() {
        BareItem bareItem = bareItem();
        return new SfItem(bareItem, parameters());
    }

    /** §4.2.3.1. */
    private BareItem bareItem() {
        if (at == to) {
            throw fail(Reason.BARE_ITEM, at);
        }
        char first = charAt(text, at);
        if (first == '-' || isDigit(first)) {
            return integerOrDecimal();
        }
        if (first == '"') {
            return string();
        }
        if (isAlpha(first) || first == '*') {
            return token();
        }
        return switch (first) {
            case ':' -> byteSequence();
            case '?' -> booleanValue();
            case '@' -> date();
            case '%' -> displayString();
            default -> throw fail(Reason.BARE_ITEM, at);
        };
    }

    /** §4.2.3.2: a key given twice keeps its first place and its last value, as {@code LinkedHashMap.put} does. */
    private Parameters parameters() {
        LinkedHashMap<String, BareItem> parameters = null;
        while (at < to && charAt(text, at) == ';') {
            at++;
            discardSpaces();
            String key = key();
            BareItem value = SfBoolean.TRUE;
            if (at < to && charAt(text, at) == '=') {
                at++;
                value = bareItem();
            }
            if (parameters == null) {
                parameters = new LinkedHashMap<>();
            }
            parameters.put(key, value);
        }
        return parameters == null ? Parameters.of() : new Parameters(parameters);
    }

    /** §4.2.3.3. */
    private String key() {
        if (at == to || !(isLcalpha(charAt(text, at)) || charAt(text, at) == '*')) {
            throw fail(Reason.KEY, at);
        }
        int start = at;
        while (at < to && isKeyChar(charAt(text, at))) {
            at++;
        }
        String key = text.subSequence(start, at).toString();
        // The copy, and not the caller's sequence, is what a value holds, and no value judges it again: a sequence
        // that changes during the read, or whose subSequence breaks its contract, fails here and makes no key that
        // could not be written.
        if (key.length() != at - start || Rfc9651.keyFault(key) >= 0) {
            throw fail(Reason.KEY, start);
        }
        return key;
    }

    /**
     * §4.2.4, read by ltr8-number: a scan from the number's start to the end of the text finds where it ends, or the
     * character its grammar refuses, and the run it found is read as an Integer, or as a Decimal where it holds a
     * point.
     */
    private BareItem integerOrDecimal() {
        int start = at;
        int end = Imports.NUMBER.scan(text, start, to);
        if (end < 0) {
            int refused = ~end;
            throw fail(Imports.numberRefused(text, refused, to), refused);
        }
        at = end;
        for (int i = start; i < end; i++) {
            if (charAt(text, i) == '.') {
                return new SfDecimal(Imports.NUMBERS.parseBigDecimal(text, start, end));
            }
        }
        return new SfInteger(Imports.NUMBERS.parseLong(text, start, end));
    }

    /** §4.2.5: a String with no escape is one copy of the text. */
    private SfString string() {
        at++;
        StringBuilder output = null;
        int run = at;
        while (at < to) {
            char c = charAt(text, at);
            if (c == '\\') {
                if (at + 1 == to) {
                    throw fail(Reason.STRING_ESCAPE, to);
                }
                char escaped = charAt(text, at + 1);
                if (escaped != '"' && escaped != '\\') {
                    throw fail(Reason.STRING_ESCAPE, at + 1);
                }
                if (output == null) {
                    output = new StringBuilder();
                }
                output.append(text, run, at).append(escaped);
                at += 2;
                run = at;
            } else if (c == '"') {
                String value = output == null ? text.subSequence(run, at).toString()
                        : output.append(text, run, at).toString();
                at++;
                return new SfString(value);
            } else if (!isPrintable(c)) {
                throw fail(Reason.STRING_CHARACTER, at);
            } else {
                at++;
            }
        }
        throw fail(Reason.STRING_UNCLOSED, to);
    }

    /** §4.2.6. */
    private SfToken token() {
        int start = at++;
        while (at < to && isTokenChar(charAt(text, at))) {
            at++;
        }
        return new SfToken(text.subSequence(start, at).toString());
    }

    /**
     * §4.2.7: the closing {@code :} found, then the alphabet judged over the whole content (step 6), and then the
     * content read by ltr8-bytes as base64 whose padding may be missing.
     */
    private SfByteSequence byteSequence() {
        int start = at + 1;
        int close = start;
        while (close < to && charAt(text, close) != ':') {
            close++;
        }
        if (close == to) {
            throw fail(Reason.BYTE_SEQUENCE_UNCLOSED, to);
        }
        for (int i = start; i < close; i++) {
            if (!isBase64Char(charAt(text, i))) {
                throw fail(Reason.BYTE_SEQUENCE_CHARACTER, i);
            }
        }
        Object read = Imports.BYTE_SEQUENCE.parse(text, start, close);
        if (read instanceof Mapped refused) {
            throw fail(refused.reason(), refused.index());
        }
        at = close + 1;
        return (SfByteSequence) read;
    }

    /** §4.2.8. */
    private SfBoolean booleanValue() {
        at++;
        if (at < to && charAt(text, at) == '1') {
            at++;
            return SfBoolean.TRUE;
        }
        if (at < to && charAt(text, at) == '0') {
            at++;
            return SfBoolean.FALSE;
        }
        throw fail(Reason.BOOLEAN_VALUE, at);
    }

    /**
     * §4.2.9, read by ltr8-datetime: the sign, if any, and no more than sixteen digits are handed to it, so it refuses
     * the sixteenth whatever follows; a point after the digits it reads makes a Decimal, which no Date is.
     */
    private SfDate date() {
        int seconds = at + 1;
        int digits = seconds < to && charAt(text, seconds) == '-' ? seconds + 1 : seconds;
        int end = digits;
        while (end < to && end - digits < 16 && isDigit(charAt(text, end))) {
            end++;
        }
        Object read = Imports.DATE.parse(text, seconds, end);
        if (read instanceof Mapped refused) {
            throw fail(refused.reason(), refused.index());
        }
        if (end < to && charAt(text, end) == '.') {
            throw fail(Reason.DATE_DECIMAL, end);
        }
        at = end;
        return new SfDate((Instant) read);
    }

    /**
     * §4.2.10. The text is read once to judge each step and count the octets, and once to make them, so that the array
     * is the octets' size and not the text's: a List of many short Display Strings allocates no more than it holds. The
     * octets are judged as UTF-8 by ltr8-unicode-units.
     */
    private SfDisplayString displayString() {
        int start = at;
        if (at + 1 == to || charAt(text, at + 1) != '"') {
            throw fail(Reason.DISPLAY_STRING_QUOTE, at + 1);
        }
        int count = 0;
        int i = at + 2;
        while (true) {
            if (i == to) {
                throw fail(Reason.DISPLAY_STRING_UNCLOSED, to);
            }
            char c = charAt(text, i);
            if (!isPrintable(c)) {
                throw fail(Reason.DISPLAY_STRING_CHARACTER, i);
            }
            if (c == '"') {
                break;
            }
            if (c == '%') {
                // Each of the two is judged in turn, so a first that is no digit is refused before the end is met.
                for (int j = i + 1; j <= i + 2; j++) {
                    if (j == to || !isLowerHex(charAt(text, j))) {
                        throw fail(Reason.DISPLAY_STRING_ESCAPE, j);
                    }
                }
                i += 3;
            } else {
                i++;
            }
            count++;
        }
        int close = i;
        byte[] octets = new byte[count];
        int written = 0;
        for (i = start + 2; i < close; written++) {
            char c = charAt(text, i);
            if (c == '%') {
                octets[written] = (byte) (hex(charAt(text, i + 1)) << 4 | hex(charAt(text, i + 2)));
                i += 3;
            } else {
                octets[written] = (byte) c;
                i++;
            }
        }
        Object decoded = Utf8.read(octets, 0, count, Reader::decoded, Reader::refusedAt);
        if (decoded instanceof Integer octet) {
            throw fail(Reason.DISPLAY_STRING_UTF8, textIndex(start + 2, octet));
        }
        at = close + 1;
        return new SfDisplayString((String) decoded);
    }

    /** The octets ltr8-unicode-units has judged to be UTF-8, decoded: none is replaced, since none is ill-formed. */
    private static Object decoded(byte[] octets, int from, int to) {
        return new String(octets, from, to - from, StandardCharsets.UTF_8);
    }

    private static Object refusedAt(byte[] octets, int from, int to, Object reason, int index, int length) {
        return index;
    }

    /** Where in a Display String's text, whose content begins at {@code i}, the octet at {@code octet} is. */
    private int textIndex(int i, int octet) {
        for (; octet > 0; octet--) {
            i += charAt(text, i) == '%' ? 3 : 1;
        }
        return i;
    }

    private static int hex(char c) {
        return isDigit(c) ? c - '0' : c - 'a' + 10;
    }

    /** §4.2's "discard any leading SP characters". */
    private void discardSpaces() {
        while (at < to && charAt(text, at) == ' ') {
            at++;
        }
    }

    /** §4.2.1's and §4.2.2's "discard any leading OWS characters": spaces and tabs. */
    private void discardOws() {
        while (at < to && (charAt(text, at) == ' ' || charAt(text, at) == '\t')) {
            at++;
        }
    }

    /**
     * The refusal of a step that fails at {@code index} for {@code reason}; or, where the text holds a character beyond
     * US-ASCII, of §4.2's step 1, which comes before every other.
     */
    private Refused fail(Reason reason, int index) {
        for (int i = from; i < to; i++) {
            if (charAt(text, i) > 0x7F) {
                return new Refused(Reason.NOT_ASCII, i);
            }
        }
        return new Refused(reason, index);
    }
}
