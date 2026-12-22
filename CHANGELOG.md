# Changelog

What each version of `ltr8-http-structured-fields` changed. Its `MAJOR.MINOR` is the project's, the same in every
port; its patch is this port's own.

## Unreleased

- The first implementation. `SfList`, `SfDictionary` and `SfItem` read a field by RFC 9651 §4.2, through `parse`,
  `tryParse`, `isValid` and a `StructuredFieldParser` built with `maxLength`, 32,768 code points unless set and at
  most 262,144, and `minLength`; a parser reads a `CharSequence`, a range of one, or a field's octets. Each value is an
  immutable record or class, judged as it is made, and written by its `toString()` as §4.1 serializes it. A text's
  refusal is a `StructuredFieldSyntaxException`, with one of 27 reasons and an index, or a
  `StructuredFieldConstraintException` of its length, under the sealed `StructuredFieldParserException`; a value's is
  a `StructuredFieldValueException`, with one of 7 reasons. None holds anything of the text.
- An Integer's and a Decimal's digits are read by ltr8-number, a Date's seconds by ltr8-datetime, a Byte Sequence's
  base64 by ltr8-bytes, and a Display String's UTF-8 by ltr8-unicode-units; a Decimal is rounded as it is made, by
  ltr8-number's writer, and holds the number it writes.
