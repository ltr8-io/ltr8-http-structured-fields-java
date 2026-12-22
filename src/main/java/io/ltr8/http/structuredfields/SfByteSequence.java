package io.ltr8.http.structuredfields;

import java.util.Arrays;

/**
 * A Byte Sequence (RFC 9651 §3.3.5): any octets. The record holds its own copy and hands out copies, so that no caller
 * can change one: {@link #value()} is a new array on every call, and {@link #length()} and {@link #octetAt(int)} read
 * it without one. Two are equal where their octets are. {@code toString()} is §4.1.8's text: the octets in base64
 * (RFC 4648 §4), padded with {@code =} and with its pad bits zero, between two {@code :}, as ltr8-bytes writes it.
 *
 * @param value the octets
 */
public record SfByteSequence(byte[] value) implements BareItem {

    /**
     * The Byte Sequence of a copy of {@code value}, which a caller may change after with no effect on it.
     *
     * @throws NullPointerException if {@code value} is null
     */
    public SfByteSequence {
        value = value.clone();
    }

    /** The octets of {@code octets} over {@code [from, to)}, copied once. */
    SfByteSequence(byte[] octets, int from, int to) {
        this(from == 0 && to == octets.length ? octets : Arrays.copyOfRange(octets, from, to));
    }

    /** The octets, a new array on every call. */
    @Override
    public byte[] value() {
        return value.clone();
    }

    /** The number of octets. */
    public int length() {
        return value.length;
    }

    /**
     * The octet at {@code index}.
     *
     * @throws IndexOutOfBoundsException if {@code index} is not within the octets
     */
    public byte octetAt(int index) {
        return value[index];
    }

    /** Two Byte Sequences are equal where their octets are. */
    @Override
    public boolean equals(Object other) {
        return other instanceof SfByteSequence that && Arrays.equals(value, that.value);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(value);
    }

    @Override
    public String toString() {
        String base64 = Imports.BASE64.text(value);
        return new StringBuilder(base64.length() + 2).append(':').append(base64).append(':').toString();
    }
}
