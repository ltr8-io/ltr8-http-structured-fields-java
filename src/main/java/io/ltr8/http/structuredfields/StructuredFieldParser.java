package io.ltr8.http.structuredfields;

import io.ltr8.http.structuredfields.StructuredFieldConstraintException.Constraint;
import io.ltr8.unicode.units.CodePoints;
import java.util.Objects;
import java.util.Optional;

/**
 * Reads a structured field of one top-level type, by RFC 9651 §4.2, and holds its text to a length: from
 * {@link SfItem#parser()}, {@link SfList#parser()} and {@link SfDictionary#parser()}, each of which tells it the type,
 * as §4.2 requires, since a field's type is the field's definition and not its text. Immutable, and safe to share
 * between threads.
 *
 * <p>The length of a text, in code points, is judged before anything else of it, by {@code minLength} and
 * {@code maxLength}, which is 32,768 unless it is set: a text of a length they refuse is refused for that, with a
 * {@link StructuredFieldConstraintException}, whether or not it is a field. A surrogate pair is one code point, and so
 * is a lone surrogate; of octets, each character of their UTF-8 is one, and so is each maximal subpart of an
 * ill-formed sequence. A range is held to its own length. No List, Dictionary, Inner List, Parameters, key, String,
 * Token or Byte Sequence is bounded but by the text's length.
 *
 * <p>The text is read by index, whole or as a range {@code [from, to)}, and must hold the field's lines joined, each
 * after the first preceded by {@code ", "} (§4.2). It must not change during a call, and nothing retains it after the
 * call returns. A field's octets are read as RFC 9651 reads them, each an ASCII character, so an octet beyond 0x7F is
 * refused, and an index counts octets.
 *
 * @param <T> the field a parse returns: {@link SfItem}, {@link SfList} or {@link SfDictionary}
 */
public final class StructuredFieldParser<T> {

    static final int DEFAULT_MAX_LENGTH = 32_768;
    static final int GREATEST_MAX_LENGTH = 8 * DEFAULT_MAX_LENGTH;

    static final StructuredFieldParser<SfItem> ITEM = SfItem.parser().build();
    static final StructuredFieldParser<SfList> LIST = SfList.parser().build();
    static final StructuredFieldParser<SfDictionary> DICTIONARY = SfDictionary.parser().build();

    private final FieldType type;
    private final int minLength;
    private final int maxLength;

    private StructuredFieldParser(Builder<T> builder) {
        this.type = builder.type;
        this.minLength = builder.minLength;
        this.maxLength = builder.maxLength;
    }

    /**
     * The field {@code text} spells.
     *
     * @throws StructuredFieldConstraintException if the text's length is one the options refuse, whether or not it is
     *         a field of the type
     * @throws StructuredFieldSyntaxException if it is not a field of the type
     * @throws NullPointerException if {@code text} is null
     */
    public T parse(CharSequence text) {
        return parse(text, 0, Objects.requireNonNull(text, "text").length());
    }

    /**
     * {@link #parse(CharSequence)} of the text {@code text} holds over {@code [from, to)}. A refusal's index is into
     * {@code text}.
     *
     * @throws StructuredFieldConstraintException if the range's length is one the options refuse
     * @throws StructuredFieldSyntaxException if it is not a field of the type
     * @throws IndexOutOfBoundsException if the range is not within {@code text}
     * @throws NullPointerException if {@code text} is null
     */
    public T parse(CharSequence text, int from, int to) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(text, "text").length());
        refuseLength(length(text, from, to));
        return parsed(text, from, to);
    }

    /**
     * {@link #parse(CharSequence)} of the octets {@code octets} holds over {@code [from, to)}, the field as it
     * arrives: each octet is a character of US-ASCII, and one beyond it is refused, {@code NOT_ASCII}. A refusal's
     * index counts octets, into {@code octets}.
     *
     * @throws StructuredFieldConstraintException if the octets' length, in the code points of their UTF-8, is one the
     *         options refuse
     * @throws StructuredFieldSyntaxException if they are not a field of the type
     * @throws IndexOutOfBoundsException if the range is not within {@code octets}
     * @throws NullPointerException if {@code octets} is null
     */
    public T parse(byte[] octets, int from, int to) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(octets, "octets").length);
        refuseLength(CodePoints.isShorterThan(octets, from, to, minLength) ? Constraint.MIN_LENGTH
                : CodePoints.isLongerThan(octets, from, to, maxLength) ? Constraint.MAX_LENGTH : null);
        return parsed(new Octets(octets), from, to);
    }

    /**
     * The field {@code text} spells, or empty where {@link #parse} would refuse it.
     *
     * @throws NullPointerException if {@code text} is null
     */
    public Optional<T> tryParse(CharSequence text) {
        int to = Objects.requireNonNull(text, "text").length();
        if (length(text, 0, to) != null) {
            return Optional.empty();
        }
        try {
            return Optional.of(read(text, 0, to));
        } catch (Refused refused) {
            return Optional.empty();
        }
    }

    /**
     * Whether {@link #parse} would return a field.
     *
     * @throws NullPointerException if {@code text} is null
     */
    public boolean isValid(CharSequence text) {
        return tryParse(text).isPresent();
    }

    /** The least length of a text, in code points. */
    public int minLength() {
        return minLength;
    }

    /** The greatest length of a text, in code points. */
    public int maxLength() {
        return maxLength;
    }

    /** The bound the text's length breaks, or null. */
    private Constraint length(CharSequence text, int from, int to) {
        if (CodePoints.isShorterThan(text, from, to, minLength)) {
            return Constraint.MIN_LENGTH;
        }
        return CodePoints.isLongerThan(text, from, to, maxLength) ? Constraint.MAX_LENGTH : null;
    }

    private void refuseLength(Constraint broken) {
        if (broken != null) {
            throw new StructuredFieldConstraintException(broken, broken == Constraint.MIN_LENGTH ? minLength
                    : maxLength);
        }
    }

    private T parsed(CharSequence text, int from, int to) {
        try {
            return read(text, from, to);
        } catch (Refused refused) {
            throw new StructuredFieldSyntaxException(refused.reason, refused.index);
        }
    }

    @SuppressWarnings("unchecked")
    private T read(CharSequence text, int from, int to) {
        return (T) Reader.read(text, from, to, type);
    }

    /**
     * The options of a {@link StructuredFieldParser}, each at its default until given; one given twice is the second.
     *
     * @param <T> the field a parse of the parser built returns
     */
    public static final class Builder<T> {

        private final FieldType type;
        private int minLength;
        private int maxLength = DEFAULT_MAX_LENGTH;

        Builder(FieldType type) {
            this.type = type;
        }

        /**
         * The greatest length of a text, in code points: 32,768 unless it is given, and 1 to 262,144. A 0 is a figure
         * given, which no parser takes.
         */
        public Builder<T> maxLength(int maxLength) {
            this.maxLength = maxLength;
            return this;
        }

        /** The least length of a text, in code points: 0 unless it is given, which refuses none. */
        public Builder<T> minLength(int minLength) {
            this.minLength = minLength;
            return this;
        }

        /**
         * The parser of these options.
         *
         * @throws IllegalArgumentException naming the option, where {@code minLength} is negative, {@code maxLength} is
         *         less than 1 or greater than 262,144, or {@code minLength} is greater than {@code maxLength}, given or
         *         by default
         */
        public StructuredFieldParser<T> build() {
            if (minLength < 0) {
                throw new IllegalArgumentException("minLength is negative: " + minLength);
            }
            if (maxLength < 1 || maxLength > GREATEST_MAX_LENGTH) {
                throw new IllegalArgumentException("maxLength is " + maxLength + ", and is from 1 to "
                        + GREATEST_MAX_LENGTH);
            }
            if (minLength > maxLength) {
                throw new IllegalArgumentException("minLength, " + minLength + ", is greater than maxLength, "
                        + maxLength);
            }
            return new StructuredFieldParser<>(this);
        }
    }
}
