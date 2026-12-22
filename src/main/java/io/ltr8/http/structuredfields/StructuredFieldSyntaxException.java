package io.ltr8.http.structuredfields;

/**
 * Thrown when a text is not the structured field it is read as, by {@code SfItem.parse}, {@code SfList.parse},
 * {@code SfDictionary.parse} and {@link StructuredFieldParser#parse}. {@link #reason()} and {@link #index()} say what
 * was wrong and where, and are the same in every port of this library; the message is for reading, and may change.
 * The exception holds nothing of the text, no character of it and nothing made from it, and has no cause, so that it
 * is safe to log: its message states the reason and the index. A caller who shows its text quotes it itself, with
 * ltr8-unicode-units' {@code Quote}.
 *
 * <p><b>The reason is the first step of RFC 9651 §4.2 that fails</b>, reading the text from the left as its
 * algorithms do. The one exception is the first step of all, which turns the text into ASCII: a text that holds a
 * character beyond US-ASCII is refused for that, {@link Reason#NOT_ASCII}, wherever else it fails.
 *
 * <p>An index points at the first character the grammar does not admit, or at the end of the text where more was
 * wanted. It counts UTF-16 units from the start of the sequence given, or octets where octets were read, so where a
 * range of it was read the index is into the caller's own buffer, counting what is before the range in the same
 * units. Every character before it within the range is ASCII, since {@code NOT_ASCII} points at the first that is
 * not, so the index less the range's start is the count of code points from that start. Every reason names a
 * position.
 *
 * <p>Refusals are not meant to be serialized; no serialized form is kept between versions.
 */
public final class StructuredFieldSyntaxException extends StructuredFieldParserException {

    /**
     * What was wrong with the text, with the index each reports. A minor version may add a reason; a caller that
     * matches every reason keeps a default arm.
     */
    public enum Reason {

        /** The text holds a character beyond US-ASCII (§4.2, step 1); the index is the first. */
        NOT_ASCII,

        /** An Item is followed by text other than spaces (§4.2, step 7); the index is its first character. */
        TRAILING_TEXT,

        /**
         * A member of a List or a Dictionary is followed by a character other than {@code ,} where a {@code ,} or
         * the end belongs (§4.2.1, §4.2.2); the index is that character.
         */
        SEPARATOR,

        /**
         * A {@code ,} of a List or a Dictionary is followed by no member, only optional whitespace (§4.2.1, §4.2.2);
         * the index is the end of the text.
         */
        TRAILING_COMMA,

        /**
         * A key, of a Dictionary member or of a parameter, does not begin with a lower-case letter or {@code *}
         * (§4.2.3.3); the index is where it belongs, that character or the end.
         */
        KEY,

        /**
         * No bare item begins where one belongs: not a digit, {@code -}, {@code "}, a letter, {@code *}, {@code :},
         * {@code ?}, {@code @} or {@code %} (§4.2.3.1); the index is where it belongs, that character or the end.
         */
        BARE_ITEM,

        /**
         * An Item of an Inner List is followed by a character other than a space or {@code )} (§4.2.1.2); the index is
         * that character.
         */
        INNER_LIST_SEPARATOR,

        /** The text ends inside an Inner List (§4.2.1.2); the index is the end. */
        INNER_LIST_UNCLOSED,

        /**
         * An Integer, a Decimal or a Date has no digit where its first belongs, at its start, after a {@code -} or
         * after a Date's {@code @} (§4.2.4); the index is where it belongs, that character or the end.
         */
        NUMBER_DIGIT,

        /** An Integer, or a Date, has more than 15 digits (§4.2.4); the index is the sixteenth. */
        INTEGER_DIGITS,

        /** A Decimal has more than 12 digits before its {@code .} (§4.2.4); the index is the {@code .}. */
        DECIMAL_INTEGER_DIGITS,

        /** A Decimal has more than 3 digits after its {@code .} (§4.2.4); the index is the fourth. */
        DECIMAL_FRACTION_DIGITS,

        /**
         * A Decimal's {@code .} is followed by no digit (§4.2.4); the index is the character after the {@code .}, or
         * the end.
         */
        DECIMAL_NO_FRACTION,

        /**
         * A String holds a character outside {@code %x20-7E} (§4.2.5); the index is that character. A character beyond
         * US-ASCII is {@link #NOT_ASCII}.
         */
        STRING_CHARACTER,

        /**
         * A {@code \} in a String is not followed by {@code "} or {@code \} (§4.2.5); the index is the character after
         * the {@code \}, or the end.
         */
        STRING_ESCAPE,

        /** A String has no closing {@code "} (§4.2.5); the index is the end. */
        STRING_UNCLOSED,

        /** A Byte Sequence has no closing {@code :} (§4.2.7); the index is the end. */
        BYTE_SEQUENCE_UNCLOSED,

        /**
         * A Byte Sequence holds a character other than a letter, a digit, {@code +}, {@code /} and {@code =}
         * (§4.2.7); the index is that character.
         */
        BYTE_SEQUENCE_CHARACTER,

        /**
         * A Byte Sequence's base64 holds a {@code =} where none may stand, or a character after the padding that
         * completes its last quantum (§4.2.7, RFC 4648 §4), as ltr8-bytes reads it with padding allowed to be missing;
         * the index is the character ltr8-bytes refuses.
         */
        BYTE_SEQUENCE_PADDING,

        /**
         * A Byte Sequence's base64 ends in a quantum of one character and no {@code =}, which holds no octet (§4.2.7,
         * RFC 4648 §4); the index is the first character of its content, after the opening {@code :}.
         */
        BYTE_SEQUENCE_LENGTH,

        /**
         * A Boolean's {@code ?} is followed by neither {@code 0} nor {@code 1} (§4.2.8); the index is the character
         * after it, or the end.
         */
        BOOLEAN_VALUE,

        /** A Date's digits are followed by a {@code .} (§4.2.9): it is a Decimal. The index is the {@code .}. */
        DATE_DECIMAL,

        /**
         * A Display String's {@code %} is not followed by {@code "} (§4.2.10); the index is the character after the
         * {@code %}, or the end.
         */
        DISPLAY_STRING_QUOTE,

        /**
         * A Display String holds a character outside {@code %x20-7E} (§4.2.10); the index is that character. A
         * character beyond US-ASCII is {@link #NOT_ASCII}.
         */
        DISPLAY_STRING_CHARACTER,

        /**
         * A {@code %} in a Display String is not followed by two lower-case hexadecimal digits (§4.2.10); the index is
         * the first of the two characters after it that is not one, or the end.
         */
        DISPLAY_STRING_ESCAPE,

        /**
         * A Display String's octets are not UTF-8 (§4.2.10), as ltr8-unicode-units judges them by the Unicode
         * Standard's Table 3-7; the index is the {@code %} or the character of the first octet of the first sequence
         * refused.
         */
        DISPLAY_STRING_UTF8,

        /** A Display String has no closing {@code "} (§4.2.10); the index is the end. */
        DISPLAY_STRING_UNCLOSED
    }

    private final Reason reason;
    private final int index;

    StructuredFieldSyntaxException(Reason reason, int index) {
        super("at index " + index + ", the text " + detail(reason));
        this.reason = reason;
        this.index = index;
    }

    /** Why the text was refused. */
    public Reason reason() {
        return reason;
    }

    /** The index, from 0, the {@link Reason} names. */
    public int index() {
        return index;
    }

    private static String detail(Reason reason) {
        return switch (reason) {
            case NOT_ASCII -> "holds a character beyond US-ASCII";
            case TRAILING_TEXT -> "has text after its Item";
            case SEPARATOR -> "has a character other than ',' after a member, where ',' or the end belongs";
            case TRAILING_COMMA -> "has a ',' followed by no member";
            case KEY -> "has no key where one belongs";
            case BARE_ITEM -> "has no bare item where one belongs";
            case INNER_LIST_SEPARATOR -> "has a character other than ' ' or ')' after an Item of an Inner List";
            case INNER_LIST_UNCLOSED -> "ends inside an Inner List";
            case NUMBER_DIGIT -> "has a number with no digit where its first belongs";
            case INTEGER_DIGITS -> "has an Integer of more than 15 digits";
            case DECIMAL_INTEGER_DIGITS -> "has a Decimal of more than 12 digits before its '.'";
            case DECIMAL_FRACTION_DIGITS -> "has a Decimal of more than 3 digits after its '.'";
            case DECIMAL_NO_FRACTION -> "has a Decimal with no digit after its '.'";
            case STRING_CHARACTER -> "has a String holding a character outside ' ' to '~'";
            case STRING_ESCAPE -> "has a '\\' in a String that escapes neither '\"' nor '\\'";
            case STRING_UNCLOSED -> "has a String with no closing '\"'";
            case BYTE_SEQUENCE_UNCLOSED -> "has a Byte Sequence with no closing ':'";
            case BYTE_SEQUENCE_CHARACTER -> "has a Byte Sequence holding a character outside base64's alphabet";
            case BYTE_SEQUENCE_PADDING -> "has a Byte Sequence whose '=' padding is misplaced or too long";
            case BYTE_SEQUENCE_LENGTH -> "has a Byte Sequence whose base64 ends in a quantum of one character";
            case BOOLEAN_VALUE -> "has a Boolean that is neither '?0' nor '?1'";
            case DATE_DECIMAL -> "has a Date that is a Decimal";
            case DISPLAY_STRING_QUOTE -> "has a '%' followed by no '\"', where a Display String begins";
            case DISPLAY_STRING_CHARACTER -> "has a Display String holding a character outside ' ' to '~'";
            case DISPLAY_STRING_ESCAPE -> "has a '%' in a Display String not followed by two lower-case hex digits";
            case DISPLAY_STRING_UTF8 -> "has a Display String whose octets are not UTF-8";
            case DISPLAY_STRING_UNCLOSED -> "has a Display String with no closing '\"'";
        };
    }
}
