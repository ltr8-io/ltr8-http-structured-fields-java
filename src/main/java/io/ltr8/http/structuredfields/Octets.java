package io.ltr8.http.structuredfields;

import java.nio.charset.StandardCharsets;

/**
 * A field's octets read as characters, each octet the character of its value, so that the reader, and the imported
 * readers it hands a part to, read octets as they read text, and an index into it is an index into the octets. An
 * octet beyond 0x7F is a character beyond US-ASCII, which §4.2's first step refuses, so no octet is decoded.
 */
final class Octets implements CharSequence {

    private final byte[] octets;

    /** {@code octets} is the caller's, read in place, and must not change during the read. */
    Octets(byte[] octets) {
        this.octets = octets;
    }

    @Override
    public int length() {
        return octets.length;
    }

    @Override
    public char charAt(int index) {
        return (char) (octets[index] & 0xFF);
    }

    @Override
    public CharSequence subSequence(int start, int end) {
        return new String(octets, start, end - start, StandardCharsets.ISO_8859_1);
    }

    @Override
    public String toString() {
        return new String(octets, StandardCharsets.ISO_8859_1);
    }
}
