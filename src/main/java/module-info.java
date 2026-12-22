/**
 * The Structured Field Values of RFC 9651, read and written -- see {@link io.ltr8.http.structuredfields}.
 */
module io.ltr8.http.structuredfields {
    requires io.ltr8.unicode.units;
    requires io.ltr8.number;
    requires io.ltr8.datetime;
    requires io.ltr8.bytes;

    exports io.ltr8.http.structuredfields;
}
