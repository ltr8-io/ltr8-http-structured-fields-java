/**
 * The Structured Field Values of RFC 9651, read and written: the field types an HTTP field is defined as, as
 * {@code Priority} is a Dictionary and {@code Cache-Status} a List, and the values they hold.
 *
 * <ul>
 *   <li>The three types a field is defined as: {@link io.ltr8.http.structuredfields.SfItem},
 *       {@link io.ltr8.http.structuredfields.SfList} and {@link io.ltr8.http.structuredfields.SfDictionary}, each
 *       read by its own {@code parse}, {@code tryParse} and {@code isValid}, and by a
 *       {@link io.ltr8.http.structuredfields.StructuredFieldParser} its {@code parser()} builds.</li>
 *   <li>What they hold: a {@link io.ltr8.http.structuredfields.Member} of a List or a Dictionary, an Item or an
 *       {@link io.ltr8.http.structuredfields.InnerList}; the {@link io.ltr8.http.structuredfields.Parameters} of
 *       each; and a {@link io.ltr8.http.structuredfields.BareItem}, one of eight types, from
 *       {@link io.ltr8.http.structuredfields.SfInteger} to {@link io.ltr8.http.structuredfields.SfDisplayString}.</li>
 *   <li>The refusals: {@link io.ltr8.http.structuredfields.StructuredFieldParserException}, sealed over a
 *       {@link io.ltr8.http.structuredfields.StructuredFieldSyntaxException} and a
 *       {@link io.ltr8.http.structuredfields.StructuredFieldConstraintException}, for a text; and a
 *       {@link io.ltr8.http.structuredfields.StructuredFieldValueException} for a value a caller builds that RFC 9651
 *       could not write.</li>
 * </ul>
 *
 * <p>Every value is immutable, judged as it is made, and written by its {@code toString()} as the one canonical text
 * RFC 9651 §4.1 writes, so a field read and written again is that text.
 *
 * <p>An Integer's and a Decimal's digits are read by ltr8-number, a Date's seconds by ltr8-datetime and a Byte
 * Sequence's base64 by ltr8-bytes, and a Decimal's text and a Byte Sequence's base64 are written by them; a text's
 * length and a Display String's UTF-8 are judged by ltr8-unicode-units. This package reads the rest of RFC 9651 itself,
 * and its refusals hold nothing of theirs.
 */
package io.ltr8.http.structuredfields;
