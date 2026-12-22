package io.ltr8.http.structuredfields;

import static io.ltr8.http.structuredfields.Rfc9651.charAt;
import static io.ltr8.http.structuredfields.Rfc9651.isDigit;

import io.ltr8.bytes.BytesEncoding;
import io.ltr8.bytes.BytesParser;
import io.ltr8.bytes.BytesRefusal;
import io.ltr8.bytes.BytesSyntaxException;
import io.ltr8.datetime.DateTimeSyntaxException;
import io.ltr8.datetime.EpochSeconds;
import io.ltr8.datetime.EpochSecondsParser;
import io.ltr8.datetime.EpochSecondsRefusal;
import io.ltr8.http.structuredfields.StructuredFieldSyntaxException.Reason;
import io.ltr8.number.DecimalRounding;
import io.ltr8.number.DecimalWriter;
import io.ltr8.number.NumberGrammar;
import io.ltr8.number.NumberParser;
import java.time.Instant;
import java.util.Arrays;

/**
 * The parts of RFC 9651 another ltr8 library reads and writes, each under the settings the hub's suite names (its
 * README, The imports), and the map from each one's refusal to this library's reason and index. A port in any
 * language hands each the same range under the same settings, so a setting changed here changes an answer the suite
 * asks for.
 *
 * <p>Every refusal of an import is answered as a {@link Mapped}, never thrown and never kept: the reader turns it into
 * its own refusal, so nothing of an import's refusal, its message or its type, reaches a caller.
 */
final class Imports {

    /** §4.2.4's Integer and Decimal: leading zeros read, no exponent, and the digits of §3.3.1 and §3.3.2. */
    static final NumberGrammar NUMBER = NumberGrammar.builder()
            .allowLeadingZeros(true)
            .refuseExponent(true)
            .maxIntegerDigits(15)
            .maxDecimalIntegerDigits(12)
            .maxFractionDigits(3)
            .build();

    /** The value of a run {@link #NUMBER} scanned, which no setting of the parser judges again. */
    static final NumberParser NUMBERS = NumberParser.builder(NUMBER).build();

    /** §4.1.5's text of a Decimal: rounded to three places, half to even, and refused past twelve digits. */
    static final DecimalWriter DECIMAL = DecimalWriter.builder()
            .maxFractionDigits(3)
            .minFractionDigits(1)
            .rounding(DecimalRounding.HALF_EVEN)
            .maxIntegerDigits(12)
            .build();

    /**
     * §4.2.9's seconds, after the {@code @}: the sign and no more than sixteen digits are handed, so its bound on
     * digits refuses the sixteenth and its own length, 17, never refuses what is handed.
     */
    static final EpochSecondsParser<Object> DATE = EpochSeconds.parser()
            .allowLeadingZeros(true)
            .maxDigits(15)
            .min(-Rfc9651.MAX_INTEGER)
            .max(Rfc9651.MAX_INTEGER)
            .maxLength(17)
            .reading(Instant::ofEpochSecond, EpochSecondsRefusal.of(Imports::dateRefused,
                    (text, from, to, constraint, bound) -> unmapped("ltr8-datetime's " + constraint),
                    (text, from, to, parser, constraint, seconds) -> unmapped("ltr8-datetime's " + constraint)))
            .build();

    /**
     * §4.2.7's base64, of the content between the colons once its alphabet is judged: padding may be missing, as
     * §4.2.7 advises ("parsers SHOULD NOT fail when "=" padding is not present").
     */
    static final BytesParser<Object> BYTE_SEQUENCE = BytesEncoding.BASE64.parser()
            .allowMissingPadding(true)
            .reading((octets, from, to) -> new SfByteSequence(Arrays.copyOfRange(octets, from, to)),
                    BytesRefusal.of(Imports::byteSequenceRefused,
                            (text, from, to, constraint, count, bound) -> unmapped("ltr8-bytes' " + constraint)))
            .build();

    /** The octets, the {@code byte[]} {@link #BYTE_SEQUENCE} makes them of, and §4.1.8 writes. */
    static final BytesEncoding BASE64 = BytesEncoding.BASE64;

    private Imports() {
    }

    /** An import's refusal, as this library's reason and index. */
    record Mapped(Reason reason, int index) {
    }

    /**
     * The reason of a {@link #NUMBER} scan of a number refused at {@code index}, {@code CHARACTER} where it is before
     * {@code end} and {@code END} at it: the first row of the suite's map that holds, by the character before the index
     * and the one at it.
     */
    static Reason numberRefused(CharSequence text, int index, int end) {
        char before = charAt(text, index - 1);
        if (before == '-') {
            return Reason.NUMBER_DIGIT;
        }
        if (before == '.') {
            return Reason.DECIMAL_NO_FRACTION;
        }
        if (index < end) {
            char at = charAt(text, index);
            if (at == '.') {
                return Reason.DECIMAL_INTEGER_DIGITS;
            }
            if (isDigit(at)) {
                // A digit is refused fifteen past an Integer's start or four past a Decimal's point, which is at
                // least one past its start, so index - 4 is within the number.
                return charAt(text, index - 4) == '.' ? Reason.DECIMAL_FRACTION_DIGITS : Reason.INTEGER_DIGITS;
            }
        }
        // A number begins with '-' or a digit and is read with no exponent, so no other refusal is met.
        return unmapped("a scan of ltr8-number");
    }

    /**
     * {@code DIGIT} at {@code index}: a digit past the bound, or no digit where one belongs, after the {@code @} or
     * the {@code -}, or at the end of what was handed.
     */
    private static Object dateRefused(CharSequence text, int from, int to, DateTimeSyntaxException.Reason reason,
            int index) {
        if (reason != DateTimeSyntaxException.Reason.DIGIT) {
            return unmapped("ltr8-datetime's " + reason);
        }
        return new Mapped(index < to && isDigit(charAt(text, index)) ? Reason.INTEGER_DIGITS : Reason.NUMBER_DIGIT,
                index);
    }

    /**
     * {@code LENGTH}, of no index, at the content's first character, a fault of the whole content; {@code PADDING} and
     * {@code TRAILING} at the character refused. The alphabet is judged before, so {@code CHARACTER} is never met.
     */
    private static Object byteSequenceRefused(CharSequence text, int from, int to, BytesEncoding encoding,
            BytesSyntaxException.Reason reason, int index) {
        return switch (reason) {
            case LENGTH -> new Mapped(Reason.BYTE_SEQUENCE_LENGTH, from);
            case PADDING, TRAILING -> new Mapped(Reason.BYTE_SEQUENCE_PADDING, index);
            default -> unmapped("ltr8-bytes' " + reason);
        };
    }

    /**
     * Raised for a refusal of an import that the settings make impossible: a fault of this library, which no text
     * should reach. It names the refusal's kind and nothing of the text.
     */
    private static <T> T unmapped(String refusal) {
        throw new IllegalStateException(refusal + " refusal has no reason of RFC 9651 mapped to it");
    }
}
