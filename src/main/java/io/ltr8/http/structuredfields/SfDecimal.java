package io.ltr8.http.structuredfields;

import io.ltr8.http.structuredfields.StructuredFieldValueException.Reason;
import io.ltr8.number.NumberConstraintException;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * A Decimal (RFC 9651 §3.3.2): a number of at most twelve digits before its point and three after it, held exactly as
 * a {@link BigDecimal}, never as a {@code double}.
 *
 * <p><b>A Decimal is rounded as it is made</b>, as §4.1.5 rounds it when it is written: to three places, to the
 * nearest and to the even digit where it is midway, by ltr8-number's writer of a decimal to places. {@link #value()} is
 * the number that writer wrote, with no trailing zero but one after the point: {@code 1.50} makes the Decimal
 * {@code 1.5}, {@code 2} makes {@code 2.0}, and {@code 2.0005} makes {@code 2.0}. So a Decimal holds at most fifteen
 * digits whatever {@code BigDecimal} it is made of, two Decimals are equal exactly where they are written alike, and
 * {@code toString()} is that text. A Decimal read from a text has three places at most, so it is the number read.
 *
 * @param value the number, rounded to three places, with no trailing zero but one after the point
 */
public record SfDecimal(BigDecimal value) implements BareItem {

    /**
     * The Decimal of {@code value} rounded to three places. It takes time in proportion to the digits of
     * {@code value}'s unscaled value, whatever its scale, as ltr8-number's writer does, and nothing after it grows with
     * {@code value}.
     *
     * @throws StructuredFieldValueException {@code DECIMAL_RANGE}, if it has more than twelve digits before its point
     *         once rounded to three places
     * @throws NullPointerException if {@code value} is null
     */
    public SfDecimal {
        // The writer's text, and not the value given, is held: a strip of a vast value's zeros is quadratic in its
        // digits on Java 21, and the text is at most fifteen digits, written by the one rule both ways.
        value = new BigDecimal(text(Objects.requireNonNull(value, "value")));
    }

    @Override
    public String toString() {
        return text(value);
    }

    /** §4.1.5's text of {@code value}, or the refusal of a value it cannot write. */
    private static String text(BigDecimal value) {
        try {
            return Imports.DECIMAL.write(value);
        } catch (NumberConstraintException tooLong) {
            throw new StructuredFieldValueException(Reason.DECIMAL_RANGE, "a Decimal has at most 12 digits before "
                    + "its point once rounded to three places, and this one has more");
        }
    }
}
