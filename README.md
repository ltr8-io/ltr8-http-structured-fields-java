# ltr8-http-structured-fields

ltr8-http-structured-fields is to be a Java library that reads and writes the Structured Field Values of
[RFC 9651](https://www.rfc-editor.org/rfc/rfc9651): the Lists, Dictionaries and Items in which new HTTP fields are
defined, such as `u=3, i`, the Dictionary a `Priority` field carries. The grammar of a field itself, RFC 9110's `token`,
`quoted-string` and list rule, is not this library's: it is [ltr8-http](https://github.com/ltr8-io/ltr8-http)'s.

It is the Java port of the ltr8-http-structured-fields project, one library in several languages, whose hub is
[ltr8-io/ltr8-http-structured-fields](https://github.com/ltr8-io/ltr8-http-structured-fields). The documentation of the
ltr8 libraries is published at https://ltr8.io.

The repository holds the build and no implementation yet, and nothing is released. What the library answers, and the
names it answers by, are settled at the hub: its `docs/surface.md`, and the open decisions of its first issue.

## Requirements

- Java 21 or later: the jar is to be compiled with `--release 21`.
- No runtime dependency yet. The library is to import its reading of a number from ltr8-number, of a count of seconds
  from ltr8-datetime and of base64 from ltr8-bytes, and to count a text's length in code points through
  ltr8-unicode-units, and to depend on nothing outside the ltr8 libraries.

The coordinates are to be `io.ltr8:ltr8-http-structured-fields`. The module and its package are proposed as
`io.ltr8.http.structured.fields`, awaiting the hub's ruling.

## Building

```
scripts/fetch-suite.sh           # the conformance suite at the hub commit SUITE_PIN names, into .suite/
./gradlew build                  # compiles, generates the Javadoc and runs the tests
./gradlew publishToMavenLocal    # installs the jars in ~/.m2, unsigned and with no version set
```

The build compiles for Java 21 on whichever JDK runs it, 21 or later, and the tests run on that JDK. To test on
another, run the build with `JAVA_HOME` set to it.

## Issues and contributions

Every port of the project is to answer the same questions, and the ports agree on a version's `MAJOR.MINOR`, which
means the same answers in each, but for the
[differences the hub lists](https://github.com/ltr8-io/ltr8-http-structured-fields/blob/main/docs/differences.md). The
patch is each port's own: a fix to that port alone, which changes no answer the suite asks for and moves no other
port's number. The hub keeps the project's conformance suite, texts and the answers every port must give, and the
suite at version `MAJOR.MINOR` is the hub at the tag `vMAJOR.MINOR.0`.

A problem with this library, or with the project, is reported at the hub's
[issues](https://github.com/ltr8-io/ltr8-http-structured-fields/issues), whichever port it concerns. Pull requests are
not accepted here: the ports must answer alike, so a change is made by the project across every port at once, from an
issue at the hub, which a pull request to one port cannot do. The hub's
[CONTRIBUTING.md](https://github.com/ltr8-io/ltr8-http-structured-fields/blob/main/CONTRIBUTING.md) gives the policy
in full.

## Origin

A draft of this library in Java was written inside ltr8-http's Java port, as
[ltr8-io/ltr8-http-java#28](https://github.com/ltr8-io/ltr8-http-java/pull/28), which is not merged. The owner made the
library a project of its own, and whether the draft's code moves here is open at the hub.

## Licence

Copyright (c) 2026, [Litterat Pty Ltd](https://litterat.io).

Apache License 2.0; see [LICENSE](LICENSE).
