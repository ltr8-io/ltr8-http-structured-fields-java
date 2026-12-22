package io.ltr8.http.structuredfields;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.ltr8.http.structuredfields.StructuredFieldSyntaxException.Reason;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * What the library takes from ltr8-number, ltr8-datetime and ltr8-bytes, at each edge of each import: every bound of a
 * bare item they read, at it, below it and past it; each row of the suite's map from an import's refusal to this
 * library's reason and index, each reached from a text; and the refusal of every one of them this library's own, with
 * no cause.
 */
class ImportsTest {

    private record Read(String text, Object answer) {
    }

    private static Read read(String text, BareItem value) {
        return new Read(text, value);
    }

    private static Read refused(String text, Reason reason, int index) {
        return new Read(text, reason + " at " + index);
    }

    private static final List<Read> BOUNDS = List.of(
            // An Integer: 15 digits, leading zeros among them (§4.2.4).
            read("999999999999999", new SfInteger(999_999_999_999_999L)),
            read("-999999999999999", new SfInteger(-999_999_999_999_999L)),
            read("000000000000007", new SfInteger(7)),
            read("-0", new SfInteger(0)),
            refused("1000000000000000", Reason.INTEGER_DIGITS, 15),
            refused("-0000000000000007", Reason.INTEGER_DIGITS, 16),
            refused("1e5", Reason.TRAILING_TEXT, 1),
            refused("+1", Reason.BARE_ITEM, 0),
            // A Decimal: 12 digits before the point and 3 after.
            read("999999999999.999", new SfDecimal(new BigDecimal("999999999999.999"))),
            read("-000000000001.500", new SfDecimal(new BigDecimal("-1.5"))),
            read("-0.0", new SfDecimal(BigDecimal.ZERO)),
            refused("1000000000000.0", Reason.DECIMAL_INTEGER_DIGITS, 13),
            refused("-1000000000000.0", Reason.DECIMAL_INTEGER_DIGITS, 14),
            refused("0.0000", Reason.DECIMAL_FRACTION_DIGITS, 5),
            refused("-1.", Reason.DECIMAL_NO_FRACTION, 3),
            refused("1.;a", Reason.DECIMAL_NO_FRACTION, 2),
            refused(".5", Reason.BARE_ITEM, 0),
            refused("-", Reason.NUMBER_DIGIT, 1),
            refused("-x", Reason.NUMBER_DIGIT, 1),
            // A Date: an Integer's 15 digits, after '@'.
            read("@999999999999999", SfDate.ofEpochSecond(999_999_999_999_999L)),
            read("@-999999999999999", SfDate.ofEpochSecond(-999_999_999_999_999L)),
            read("@-000000000000001", new SfDate(Instant.ofEpochSecond(-1))),
            read("@0", new SfDate(Instant.EPOCH)),
            refused("@1000000000000000", Reason.INTEGER_DIGITS, 16),
            refused("@-1000000000000000", Reason.INTEGER_DIGITS, 17),
            refused("@00000000000000000000000000", Reason.INTEGER_DIGITS, 16),
            refused("@", Reason.NUMBER_DIGIT, 1),
            refused("@-", Reason.NUMBER_DIGIT, 2),
            refused("@--1", Reason.NUMBER_DIGIT, 2),
            refused("@+1", Reason.NUMBER_DIGIT, 1),
            refused("@1.5", Reason.DATE_DECIMAL, 2),
            refused("@1.", Reason.DATE_DECIMAL, 2),
            refused("@1234567890123.5", Reason.DATE_DECIMAL, 14),
            // A Byte Sequence: base64 with padding absent or short, and no '=' past it.
            read("::", new SfByteSequence(new byte[0])),
            read(":YQ:", new SfByteSequence(new byte[] {'a'})),
            read(":YQ=:", new SfByteSequence(new byte[] {'a'})),
            read(":YQ==:", new SfByteSequence(new byte[] {'a'})),
            read(":YWI:", new SfByteSequence(new byte[] {'a', 'b'})),
            read(":YWI=:", new SfByteSequence(new byte[] {'a', 'b'})),
            read(":YR==:", new SfByteSequence(new byte[] {'a'})),
            refused(":Y:", Reason.BYTE_SEQUENCE_LENGTH, 1),
            refused("1;a=:YWJjZ:", Reason.BYTE_SEQUENCE_LENGTH, 5),
            refused(":YQ===:", Reason.BYTE_SEQUENCE_PADDING, 5),
            refused(":YWI==:", Reason.BYTE_SEQUENCE_PADDING, 5),
            refused(":YWJj=:", Reason.BYTE_SEQUENCE_PADDING, 5),
            refused(":=:", Reason.BYTE_SEQUENCE_PADDING, 1),
            refused(":Y=Q=:", Reason.BYTE_SEQUENCE_PADDING, 2),
            refused(":YQ=#:", Reason.BYTE_SEQUENCE_CHARACTER, 4),
            refused(":YQ-_:", Reason.BYTE_SEQUENCE_CHARACTER, 3));

    @Test
    void eachBoundOfAnImportedBareItemIsReadAtItAndRefusedPastIt() {
        List<String> wrong = new ArrayList<>();
        for (Read each : BOUNDS) {
            Object answer = answer(each.text());
            if (!answer.equals(each.answer())) {
                wrong.add(each.text() + ": " + answer + ", not " + each.answer());
            }
        }
        assertEquals(List.of(), wrong);
    }

    /**
     * Each row of the map of the suite's README, reached through its import, at the index it gives: ltr8-number's
     * refusal after a '-', after a '.', at a '.', at a fourth digit after one, and at a sixteenth digit; ltr8-datetime's
     * digit refusal, at a digit and at another character; ltr8-bytes' length, padding and trailing refusals.
     */
    @Test
    void eachRowOfTheMapIsReachedFromAText() {
        assertEquals(List.of("NUMBER_DIGIT at 3", "DECIMAL_NO_FRACTION at 4", "DECIMAL_INTEGER_DIGITS at 15",
                "DECIMAL_FRACTION_DIGITS at 7", "INTEGER_DIGITS at 17", "INTEGER_DIGITS at 18", "NUMBER_DIGIT at 3",
                "BYTE_SEQUENCE_LENGTH at 3", "BYTE_SEQUENCE_PADDING at 3", "BYTE_SEQUENCE_PADDING at 7"),
                List.of(answer("a=-;"), answer("a=1.;"), answer("a=1234567890123.4"), answer("a=1.1234"),
                        answer("a=1234567890123456"), answer("a=@1234567890123456"), answer("a=@x"),
                        answer("a=:Y:"), answer("a=:=:"), answer("a=:YQ===:")).stream().map(Object::toString).toList());
    }

    /** A row no text reaches is a fault of this library, and says so, never passing the import's refusal on. */
    @Test
    void aRefusalNoRowMapsIsAFaultOfThisLibrary() {
        IllegalStateException fault = assertThrows(IllegalStateException.class,
                () -> Imports.numberRefused("12", 0, 2, 2));
        assertNull(fault.getCause());
    }

    /** The texts each import refuses are refused with this library's refusal, which holds no cause. */
    @Test
    void anImportsRefusalIsThisLibrarysOwn() {
        for (Read each : BOUNDS) {
            if (each.answer() instanceof String) {
                StructuredFieldSyntaxException refused = assertThrows(StructuredFieldSyntaxException.class,
                        () -> SfItem.parse(each.text()));
                assertSame(StructuredFieldSyntaxException.class, refused.getClass());
                assertNull(refused.getCause(), each.text());
                assertEquals(0, refused.getSuppressed().length, each.text());
            }
        }
    }

    /** The ceiling of the length, 262,144 code points, is read where it is set, and one past it refused. */
    @Test
    void theCeilingOfTheLengthIsReadAndOnePastItRefused() {
        StructuredFieldParser<SfList> parser = SfList.parser().maxLength(262_144).build();
        String members = "ab, ".repeat(65_535) + "abcd";
        assertEquals(262_144, members.length());
        assertEquals(65_536, parser.parse(members).members().size());
        StructuredFieldConstraintException refused = assertThrows(StructuredFieldConstraintException.class,
                () -> parser.parse(members + "e"));
        assertEquals(StructuredFieldConstraintException.Constraint.MAX_LENGTH, refused.constraint());
        assertEquals(262_144, refused.bound());
        byte[] octets = members.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        assertEquals(65_536, parser.parse(octets, 0, octets.length).members().size());
    }

    private static Object answer(String text) {
        boolean member = text.startsWith("a=");
        try {
            return member ? SfDictionary.parse(text).get("a").orElseThrow() : SfItem.parse(text).bareItem();
        } catch (StructuredFieldSyntaxException e) {
            return e.reason() + " at " + e.index();
        }
    }
}
