package io.ltr8.http.structuredfields;

import io.ltr8.datetime.EpochSeconds;
import io.ltr8.http.structuredfields.StructuredFieldValueException.Reason;
import java.time.Instant;
import java.util.Objects;

/**
 * A Date (RFC 9651 §3.3.7): a whole number of seconds, of at most fifteen digits signed, from 1970-01-01T00:00:00Z,
 * leap seconds excluded. An {@link Instant} holds every one exactly, as {@link Instant#ofEpochSecond(long)} makes it,
 * on the same time scale. {@code toString()} is §4.1.10's text: {@code @} and the seconds, as
 * {@code @1659578233}, the count written by ltr8-datetime.
 *
 * @param value the instant, a whole second
 */
public record SfDate(Instant value) implements BareItem {

    /**
     * The Date {@code value}.
     *
     * @throws StructuredFieldValueException {@code DATE_RANGE}, if it holds a fraction of a second, as
     *         {@code Instant.now()} does and {@code truncatedTo(ChronoUnit.SECONDS)} does not, or is more than
     *         999,999,999,999,999 seconds from 1970-01-01T00:00:00Z
     * @throws NullPointerException if {@code value} is null
     */
    public SfDate {
        range(Objects.requireNonNull(value, "value").getEpochSecond(), value.getNano());
    }

    /**
     * The Date {@code seconds} from 1970-01-01T00:00:00Z, as a count is read and written. Any {@code long} is judged
     * before an {@link Instant} is made of it, so a count past the billion years either side of 1970 that an
     * {@code Instant} holds is refused as any other count out of range is.
     *
     * @throws StructuredFieldValueException {@code DATE_RANGE}, if it is beyond 999,999,999,999,999 either way
     */
    public static SfDate ofEpochSecond(long seconds) {
        range(seconds, 0);
        return new SfDate(Instant.ofEpochSecond(seconds));
    }

    private static void range(long seconds, int nanos) {
        if (nanos != 0 || seconds < -Rfc9651.MAX_INTEGER || seconds > Rfc9651.MAX_INTEGER) {
            throw new StructuredFieldValueException(Reason.DATE_RANGE, "a Date is a whole number of seconds from "
                    + "-999,999,999,999,999 to 999,999,999,999,999 after 1970-01-01T00:00:00Z, and this one is not");
        }
    }

    @Override
    public String toString() {
        return "@" + EpochSeconds.text(value.getEpochSecond());
    }
}
