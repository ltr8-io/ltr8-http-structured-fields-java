# ltr8-http-structuredfields

ltr8-http-structuredfields is a Java library that reads and writes the Structured Field Values of
[RFC 9651](https://www.rfc-editor.org/rfc/rfc9651): the Lists, Dictionaries and Items in which new HTTP fields are
defined, such as `u=3, i`, the Dictionary a `Priority` field carries. The grammar of a field itself, RFC 9110's `token`,
`quoted-string` and list rule, is not this library's: it is [ltr8-http](https://github.com/ltr8-io/ltr8-http)'s.

It is the Java port of the ltr8-http-structuredfields project, one library in several languages, whose hub is
[ltr8-io/ltr8-http-structuredfields](https://github.com/ltr8-io/ltr8-http-structuredfields). The documentation of the
ltr8 libraries is published at https://ltr8.io.

Nothing is released. What the library answers, and the names it answers by, are proposed at the hub, in its
`docs/surface.md` and its conformance suite, and the open decisions are its first issue: this port is built to that
proposal, and changes with the rulings.

## Requirements

- Java 21 or later: the jar is compiled with `--release 21`.
- Four runtime dependencies, each an ltr8 library, and none outside them:
  [ltr8-number](https://github.com/ltr8-io/ltr8-number) reads an Integer's and a Decimal's digits and writes a
  Decimal's text; [ltr8-datetime](https://github.com/ltr8-io/ltr8-datetime) reads and writes a Date's count of seconds;
  [ltr8-bytes](https://github.com/ltr8-io/ltr8-bytes) reads and writes a Byte Sequence's base64; and
  [ltr8-unicode-units](https://github.com/ltr8-io/ltr8-unicode-units) 1.0.0 counts a text's code points and reads a
  Display String's UTF-8. The first three are taken at commits no release holds yet ([Building](#building)).

The coordinates are to be `io.ltr8:ltr8-http-structuredfields`. The module is `io.ltr8.http.structuredfields`,
exporting the package of the same name. The coordinates follow the project's name, which the owner set on 2026-12-23,
and the module and package are that name with each hyphen a dot, as every ltr8 library's are.

## A first look

A field's type is the field's definition, not its text, so the caller names it: `Priority` (RFC 9218) is a
Dictionary.

```java
SfDictionary priority = SfDictionary.parse("u=3, i");
long urgency = priority.get("u").orElse(null) instanceof SfItem(SfInteger(long u), Parameters p)
        && u >= 0 && u <= 7 ? u : 3;
boolean incremental = priority.get("i").orElse(null) instanceof SfItem(SfBoolean(boolean i), Parameters p) && i;
```

`Cache-Status` (RFC 9211) is a List of Items with parameters:

```java
SfList status = SfList.parse("ExampleCache; hit, Origin; fwd=uri-miss; stored");
for (Member member : status.members()) {
    if (member instanceof SfItem(BareItem cache, Parameters parameters)) {
        boolean hit = parameters.get("hit").orElse(null) instanceof SfBoolean(boolean b) && b;
    }
}
```

A value is written by its `toString()`, as RFC 9651 §4.1 serializes it, the one canonical text:

```java
SfList.of(new SfItem(new SfToken("ExampleCache"), Parameters.of().with("hit", new SfBoolean(true))))
        .toString();                                       // ExampleCache;hit
SfDictionary.parse("a=1,  b=?1;x").toString();             // a=1, b;x
```

## The public types

| Type | What it is |
|---|---|
| `SfList`, `SfDictionary`, `SfItem` | The three types a field is defined as, each read by `parse`, `tryParse` and `isValid`, and by a parser its `parser()` builds |
| `Member` | What a List or a Dictionary holds: an `SfItem` or an `InnerList`, a sealed interface |
| `InnerList` | A list of Items, with parameters |
| `Parameters` | The ordered map of keys to bare items that each Item and Inner List carries |
| `BareItem` | One of eight records, a sealed interface |
| `SfInteger` | An Integer, a `long` from -999,999,999,999,999 to 999,999,999,999,999 |
| `SfDecimal` | A Decimal, a `BigDecimal`, of at most 12 digits before the point once rounded to three places |
| `SfString` | A String, of the characters U+0020 to U+007E |
| `SfToken` | A Token, an RFC 9110 `tchar` run with `:` and `/`, beginning with a letter or `*` |
| `SfByteSequence` | A Byte Sequence, its octets |
| `SfBoolean` | A Boolean |
| `SfDate` | A Date, an `Instant` of whole seconds, within 999,999,999,999,999 seconds of 1970 |
| `SfDisplayString` | A Display String, of Unicode scalar values |
| `StructuredFieldParser`, its `Builder` | A reader of one type, with a bound on the text's length |
| `StructuredFieldParserException` | The sealed base of a text's refusals: `StructuredFieldSyntaxException` or `StructuredFieldConstraintException` |
| `StructuredFieldValueException` | The refusal of a value that RFC 9651 could not write |

Every value is immutable, and equal to another of the same content in the same order. A Dictionary's and a
Parameters' keys keep the order of their first appearance, and a key given again takes the place of the first with the
later value, as §4.2.2 reads a key repeated. A Byte Sequence copies the octets it is given and those it answers.

A value is judged as it is made: a key that is not RFC 9651's `key`, an Integer, a Decimal or a Date out of range, a
String or a Token of a character it cannot hold, and a Display String with a lone surrogate are each refused with a
`StructuredFieldValueException`, whose `reason()` names the rule: `KEY`, `INTEGER_RANGE`, `DECIMAL_RANGE`,
`STRING_CHARACTER`, `TOKEN`, `DATE_RANGE` and `DISPLAY_STRING_SCALAR`. So a value that is made can be written.

A Decimal is rounded as it is made, as §4.1.5 rounds it when it is written: to three places, the even digit at a
midpoint. Its `value()` is the number written, with no trailing zero but the one after the point:
`new SfDecimal(new BigDecimal("0.0005"))` is the Decimal `0.0`, and equal to `new SfDecimal(BigDecimal.ZERO)`. So a
Decimal holds at most fifteen digits whatever it is made of, and two are equal exactly where they are written alike.

`SfDate.ofEpochSecond(long)` makes a Date of a count, and refuses a count out of range as `DATE_RANGE` before an
`Instant` is made of it.

## What it reads, and what it refuses

A text is read by RFC 9651 §4.2, as the type the caller names. It is the field's lines joined, each after the first
preceded by `", "`, as §4.2 says a field of several lines is read. A text, or a range `[from, to)` of one, is read as a
`CharSequence`, and a field's octets as they arrive, by `parse(byte[], from, to)`, each octet an ASCII character.

Refused with a `StructuredFieldSyntaxException`: anything that is not a field of the type. Its `reason()` is a code
saying what is wrong, one of 27, and its `index()` where. The reason and the position are the contract between the
ports; the hub's cases count the position in code points of the text from its start, or in octets where the text is
octets. This port's `index()` counts the caller's own units from the start of what the caller handed: UTF-16 units of
the `CharSequence`, or octets of the `byte[]`, and over a range `[from, to)` from the start of the whole sequence or
array, not from `from`. Every character before a refusal's index within what is read is ASCII, since a character
beyond it is refused at the first. So over a whole text the index is also its count of code points. Over a range, the
characters before `from` are the caller's own and may be of any kind, and the index counts them in UTF-16 units: a
character beyond U+FFFF before `from` counts two. `index() - from` is always the count of code points from the range's
start.

A character beyond US-ASCII is refused `NOT_ASCII` at the first, before every other reason; only the text's length is
judged before it. A text that ends inside a String, a Byte Sequence, a Display String or an Inner
List is refused at its end, and so is a `,` with no member after it. A number refused for its digits is refused at the
digit past the bound. A minor version may add a reason; a caller that matches every reason keeps a default arm.

A refusal holds nothing of the text, and is safe to log: no character of it and no part of it, in its message or its
accessors, and no cause. Its message is the index and the reason's words, as
`at index 4, the text has a String with no closing '"'`. Refusals are not meant to be serialized; no serialized form is
kept between versions.

Both kinds of refusal are a `StructuredFieldParserException`, a sealed base that permits these two and no other, and
which extends `IllegalArgumentException`:

```java
try {
    return SfDictionary.parse(text);
} catch (StructuredFieldParserException e) {
    throw switch (e) {
        case StructuredFieldSyntaxException s -> new BadRequest("not a Dictionary: " + s.reason() + " at " + s.index());
        case StructuredFieldConstraintException c -> new BadRequest("too long or too short: " + c.bound());
    };
}
```

`StructuredFieldValueException`, the refusal of a value made, is not of the base: it is a caller's mistake in its own
values, where the base's are of a text received. It extends `IllegalArgumentException` too.

`tryParse` answers an empty `Optional` and `isValid` false where `parse` would refuse. Nothing returns null.

## The bound on a text's length

Every read holds its text to a maximum length:

| What is read as a structured field | Default `maxLength` | At most | What is counted |
|---|---|---|---|
| a List, a Dictionary or an Item, by every read of `SfList`, `SfDictionary`, `SfItem` and `StructuredFieldParser` | 32,768 | 262,144 | code points of the text |

The bound is this library's: RFC 9651 gives a field none, and asks a parser to read at least 1,024 members of a List or
a Dictionary, 256 of an Inner List, 256 parameters, keys of 64 characters, Strings of 1,024, Tokens of 512 and Byte
Sequences of 16,384 octets (§3). The default holds each of those alone. Nothing within a field is bounded but by the
text's length. A character beyond U+FFFF counts one code point, as does a lone surrogate; of octets, each character of
their UTF-8 counts one.

A text past its bound, or short of a `minLength` set, is refused for that before it is read, whatever else is wrong
with it, with a `StructuredFieldConstraintException`. Its `constraint()` is `MAX_LENGTH` or `MIN_LENGTH`, its `bound()`
the option's figure, and it has no index. A caller raises the bound with the builder:

```java
StructuredFieldParser<SfList> parser = SfList.parser().maxLength(262_144).build();
```

`maxLength` is from 1 to 262,144 and `minLength` from 0 to `maxLength`. The builder refuses others with an
`IllegalArgumentException` that is no `StructuredFieldParserException`, since it is of the caller's options.

## Conformance

The hub's conformance suite, 8,659 cases at the commit this port's `SUITE_PIN` names, 2,162 of them the HTTP working
group's own tests, is run in full by `HubVectorsTest`, each case through every entry point: the parser of the case's
options, each type's own reads, a range of a larger text, a sequence that is no `String`, the text's UTF-8 octets
whole and as a range, `tryParse` and `isValid`, and a value made with the public constructors and written. A case is
held to its verdict, its value, its reason, its index and its written text. No case is skipped: the port has every
capability the suite asks of one.

## Rules a newcomer meets

- **A field's type is the caller's to name.** The same text may be a List and a Dictionary, as `a, b` is, with other
  values; §4.2 reads it as the field's definition says.
- **An empty text is an empty List or Dictionary, and no Item.** An empty List or Dictionary is written as the empty
  text, which a field of no lines is.
- **A Boolean true is written by its key alone** where it is a Dictionary's member or a parameter, as `i` and `;hit`
  are, and read so.
- **Index is in the caller's units**: UTF-16 units of a `CharSequence`, or octets of a `byte[]`, from the start of
  the whole sequence where a range is read. The hub's cases count code points, and the suite's reader converts.
- **A key is lower-case**: `A=1` is refused `KEY`, and `SfDictionary.of().with("A", ...)` is refused `KEY` as it is
  made.
- **A Decimal is not rounded as it is read**: a text of more than three places is refused, as §4.2.4 says.

## Building

```
scripts/fetch-suite.sh           # the conformance suite at the hub commit SUITE_PIN names, into .suite/
scripts/fetch-deps.sh            # ltr8-number, ltr8-datetime and ltr8-bytes at the commits DEPENDENCY_PINS names
./gradlew build                  # compiles, generates the Javadoc and runs the tests
./gradlew publishToMavenLocal    # installs the jars in ~/.m2, unsigned and with no version set
```

Three of the libraries this one imports from hold what it needs in commits that no release holds yet.
`DEPENDENCY_PINS` names the commit of each one's Java port, and `scripts/fetch-deps.sh` puts each into `.deps/`: from
the clone beside this one where it holds the commit, read from the commit and not from its working tree, and otherwise
from GitHub. The build includes each as a build of its own, so Gradle builds its jar and puts it where the build file
names the module, with no version; the POM names the version each resolved to. The build refuses a `.deps/` at
another commit, and says to run the script. Nothing is published. When the three are released, the pins and the
script go, and the build names their versions.

The build compiles for Java 21 on whichever JDK runs it, 21 or later, and the tests run on that JDK. To test on
another, run the build with `JAVA_HOME` set to it.

## Issues and contributions

Every port of the project is to answer the same questions, and the ports agree on a version's `MAJOR.MINOR`, which
means the same answers in each, but for the
[differences the hub lists](https://github.com/ltr8-io/ltr8-http-structuredfields/blob/main/docs/differences.md). The
patch is each port's own: a fix to that port alone, which changes no answer the suite asks for and moves no other
port's number. The hub keeps the project's conformance suite, texts and the answers every port must give, and the
suite at version `MAJOR.MINOR` is the hub at the tag `vMAJOR.MINOR.0`.

A problem with this library, or with the project, is reported at the hub's
[issues](https://github.com/ltr8-io/ltr8-http-structuredfields/issues), whichever port it concerns. Pull requests are
not accepted here: the ports must answer alike, so a change is made by the project across every port at once, from an
issue at the hub, which a pull request to one port cannot do. The hub's
[CONTRIBUTING.md](https://github.com/ltr8-io/ltr8-http-structuredfields/blob/main/CONTRIBUTING.md) gives the policy
in full.

## Origin

A draft of this library in Java was written inside ltr8-http's Java port, as
[ltr8-io/ltr8-http-java#28](https://github.com/ltr8-io/ltr8-http-java/pull/28), which was closed unmerged on
2026-12-23. The owner made the library a project of its own, since the draft restated parsers other ltr8 libraries
hold. This port starts from the draft's types and reader, and imports the numbers, the Dates and the base64 the draft
read itself.

## Licence

Copyright (c) 2026, [Litterat Pty Ltd](https://litterat.io).

Apache License 2.0; see [LICENSE](LICENSE).
