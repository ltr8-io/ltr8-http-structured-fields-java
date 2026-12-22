package io.ltr8.http.structuredfields;

import io.ltr8.http.structuredfields.StructuredFieldValueException.Reason;
import io.ltr8.number.NumberConstraintException;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * A Decimal (RFC 9651 §3.3.2): a number of at most twelve digits before its point and three after it, held exactly as
 * a {@link BigDecimal}, never as a {@code double}.
 *
 * <p><b>A Decimal is rounded when it is written</b>, as §4.1.5 rounds it: {@code toString()} is the number rounded to
 * three places, to the nearest and to the even digit where it is midway, with no trailing zero but one after the
 * point, as ltr8-number's writer of a decimal to places writes it: {@code 1.5}, {@code -0.25}, {@code 10.0}, and
 * {@code 2.0} for {@code 2.0005}. A Decimal read from a text has three places at most, so it is written as it was read
 * but for its zeros. {@link #value()} is the number as made, of its own scale: {@code 1.50} and {@code 1.5} make equal
 * Decimals, held as {@code 1.5}, and {@code 2} is held as {@code 2.0}. Two Decimals are equal where their numbers are,
 * so {@code 2.0005} and {@code 2.0} are not, though each is written {@code 2.0}.
 *
 * @param value the number, with no trailing zero but one after the point
 */
public record SfDecimal(BigDecimal value) implements BareItem {

    /**
     * The Decimal {@code value}.
     *
     * @throws StructuredFieldValueException {@code DECIMAL_RANGE}, if it has more than twelve digits before its point
     *         once rounded to three places
     * @throws NullPointerException if {@code value} is null
     */
    public SfDecimal {
        text(Objects.requireNonNull(value, "value"));
        BigDecimal stripped = value.stripTrailingZeros();
        value = stripped.scale() < 1 ? stripped.setScale(1) : stripped;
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
