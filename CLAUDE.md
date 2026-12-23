# ltr8-http-structuredfields — RFC 9651 Structured Field Values for HTTP

A Java library that reads and writes the Structured Field Values of RFC 9651: the Lists, Dictionaries and Items in
which new HTTP fields are defined. Its package and module are `io.ltr8.http.structuredfields`: the project's name with
each hyphen a dot, by the family's pattern. The owner has not ruled on the package apart from the project's name. Its
runtime dependencies are of the ltr8 family alone: it may depend on another ltr8 library, and on nothing outside the
family. It imports an Integer's and a Decimal's digits and a Decimal's text from ltr8-number, a Date's
seconds from ltr8-datetime, a Byte Sequence's base64 from ltr8-bytes, and a text's length in code points and a Display
String's UTF-8 from ltr8-unicode-units, as the hub's `docs/surface.md` and the suite's README say, and maps each
import's refusal to its own reason and index by that README's map, never passing one through. The first three are
taken at commits no release holds yet (Build).

`README.md` is the account a consumer reads. Outstanding work is the hub's issues, and this repository keeps no list
of its own.

This repository is the Java port of the ltr8-http-structuredfields project, one library in several languages, managed
from its hub, `ltr8-io/ltr8-http-structuredfields`. On the development machine the clones are sorted by kind: this
repository is `java/ltr8-http-structuredfields-java` and the hub `hubs/ltr8-http-structuredfields`, so the hub is
`../../hubs/ltr8-http-structuredfields` from here. The hub holds what every port shares: the issues, the conformance
suite (`conformance/`), each question's name in each language (`docs/surface.md`), the differences that are deliberate
(`docs/differences.md`) and the rules of a release (`docs/releasing.md`). Its first issue holds the project's open
decisions, which await the owner.

- **No port is the reference.** Two ports that differ are settled by RFC 9651, and never by what another port answers.
- **The value's type is the host's, where it has one.** Each value the library reads is answered with the JDK's own
  type for it, preferably an immutable one, and no new type is defined beside it: the library parses strictly itself,
  answers with the JDK's type, and adds what the type lacks as functions over it. Where the JDK has no such type, or
  its type cannot hold the standard's value exactly, the library defines its own. The ports agree in their answers,
  not in their types.
- **A parser refuses with a typed syntax exception** that carries a stable reason code and an index, and nothing
  returns null. The library has a sealed base for its refusals. A refusal holds nothing of the input: no quotation, no
  part of the text and no cause from the JDK, but a reason, an index and a length or count, so that it is safe to log.
  The reason and the index are the contract between ports; the message is this port's own. A check that answers a
  boolean, with no exception, may stand beside a parser.
- **Options are named by the family's rule.** A boolean option is off when unset, and off is the standard's reading:
  `allowX` admits what RFC 9651 refuses, and `refuseX` refuses what it admits. An option that changes what the grammar
  reads gives a syntax refusal; one that judges the value read gives a constraint named for it.
- **Every type of a variable length has a maximum length by default**, which a caller can raise to an upper bound of
  eight times it, counted in code points. A field's is proposed at 32,768, at most 262,144, awaiting the hub's
  ruling.
- **No class implements `Serializable`**, and none uses any other part of Java's serialization. An exception inherits
  it from `Throwable`: its serialized form is no part of what the library promises, no test holds it, and the
  library's documentation says that its refusals are not meant to be serialized and that no serialized form is kept
  between versions. No class declares a `serialVersionUID`, the build passes `-Xlint:-serial`, and no field is typed
  for serialization's sake.
- **A change starts from an issue at the hub**, which commits and pull requests reference as
  `Refs ltr8-io/ltr8-http-structuredfields#N` and never close: an issue that names ports is closed at the hub, when
  its fix is released in every port it names. No issue is opened in this repository, and no pull request is taken from
  outside the project: a change is made across every port at once.
- **The ports agree on `MAJOR.MINOR`, and the patch is this port's own.** Every port at `X.Y` gives the answers of the
  conformance suite at `X.Y`, which is the hub at the tag `vX.Y.0`, but for the differences `docs/differences.md`
  lists. A minor or major version changes what a caller sees, and is released in every port together. A patch fixes
  this port alone, changes no answer the suite asks for, and moves no other port's number.
- **No version is set.** `build.gradle.kts` sets no `version`, so Gradle's `unspecified` stands, and nothing in the
  README or the changelog names one, until the owner has agreed that a version is ready to be released.

A draft of this library was written inside ltr8-http's Java port, ltr8-io/ltr8-http-java#28, and was closed unmerged
on 2026-12-23. This port starts from its types and its reader, and imports what the draft read itself.

The project was created on 2026-12-22 as ltr8-http-structured-fields, and this repository as
ltr8-io/ltr8-http-structured-fields-java. Both were renamed on 2026-12-23, on the owner's word: "close ltr8-http-java#28
and rename to ltr8-http-structuredfields". GitHub redirects the old names. The package and module are unchanged.

## Build

```
scripts/fetch-suite.sh           # the conformance suite at the hub commit SUITE_PIN names, into .suite/
scripts/fetch-deps.sh            # ltr8-number, ltr8-datetime and ltr8-bytes at DEPENDENCY_PINS, into .deps/
./gradlew build                  # compiles, generates the Javadoc (doclint) and runs the tests
./gradlew publishToMavenLocal    # unsigned, and needs no key
scripts/check-line-length.sh     # lines this working tree adds over 125 characters
```

The build compiles for Java 21 on whichever JDK runs it. The tests run on that JDK, so a change is tested on Java 21
and on the latest by running the build under each (`JAVA_HOME`).

`scripts/fetch-suite.sh` brings the hub's `conformance/cases/`, at the commit `SUITE_PIN` names, into `.suite/cases/`,
and that commit into `.suite/PIN`: from the hub's clone at `../../hubs/ltr8-http-structuredfields` when it holds the
commit, and otherwise from GitHub. It replaces a `.suite/` at another commit and leaves one at the pin alone. CI runs it
before the build. `.suite/` is ignored by git and is in no jar. The suite's `README.md` is the contract a reader is
written to. The reader, `HubVectorsTest` over `io.ltr8.vectors.HubSuite`, fails without `.suite/` or with
`.suite/PIN` other than `SUITE_PIN`, and skips nothing. Moving the pin is a change of its own.

`scripts/fetch-deps.sh` brings each port `DEPENDENCY_PINS` names, at its commit, into `.deps/<repository>/`, and the
commit into `.deps/<repository>.pin`: by `git archive` from the clone beside this one when it holds the commit, so that
its working tree is never read, and otherwise from GitHub. `settings.gradle.kts` includes each as a build of its own,
and refuses a `.deps/` at another commit. Gradle builds each one's jar and substitutes it for the module the build
file names with no version. CI runs the script before the build. `.deps/` is ignored by git. Moving a pin is a change
of its own; when the three are released, the pins and the script go and the build names their versions.

## A change

All work goes through a pull request: a branch off `main`, a pull request against `main`, and nothing committed to
`main` directly. A commit to a branch waits for nothing. `main` requires a pull request and the checks `Java 21` and
`Java 27`, and holds administrators to it.

A pull request of code is assessed by an agent that did not write it, one given this repository and the pull request
and nothing else, and its assessment is a comment on the pull request. Code is everything but prose: sources, tests,
the build, the workflow and the scripts. A pull request of documentation alone, the Markdown files, needs no
assessment. The hub's manager merges, as a merge commit, when the assessment is clean and CI is green for the head
commit. A finding goes back to the writer, and the pull request is assessed again.

Whoever writes a change does not assess it and does not merge it.

### Before a pull request

Run these and report the results; fix what fails.

1. **Tests for the area, then `./gradlew build`, on Java 21 and on the latest Java installed.** The build compiles for
   21 whichever JDK runs it, and the tests run on that JDK: `JAVA_HOME=<jdk> ./gradlew build` for each. `build` runs
   javadoc, so a dangling `{@link}` fails here. Count the tests that ran from `build/test-results`, not the last line.
2. **A fix's test fails without the fix.** Undo the main-code change in the working tree, rerun the new test, watch it
   fail, restore. Say in the report that you did. A test that passes either way guards nothing.
3. **`scripts/check-line-length.sh main`**: lines the branch adds over 125 *characters*.
4. **Comments in every edited class say why, never what**: the ones the edit made untrue or unnecessary are deleted,
   and none was added to describe the change (Conventions).
5. **`README.md` says what the library now does.** A change a caller can see changes the README and the changelog's
   `## Unreleased` in the same pull request.
6. **This file's invariants are updated only if an invariant changed**, and each still names the test that holds it.
7. **Check the hub's open issues**, which are the outstanding work
   (`gh issue list -R ltr8-io/ltr8-http-structuredfields`). Ask of *each* "does this branch settle it, or make it
   false?", and name each one that it does in the report, for the manager. Closing an issue is the hub's.

### The pull request

1. The issue at the hub that the work starts from (`gh issue view <n> -R ltr8-io/ltr8-http-structuredfields`): the
   defect or the goal, and the durable record of *why*. It exists before the work does. No issue is opened in this
   repository; where the work has none at the hub, say so and wait for it.
2. One commit, or the cadence the manager set; the message ends `Refs ltr8-io/ltr8-http-structuredfields#N`, then the
   co-author line. Never a closing keyword (`Closes`, `Fixes`), in the commit or in the pull request.
3. `git push -u origin <branch>`, then `gh pr create --base main`.
4. CI, matched to the head commit: `gh pr checks --watch` can return at once with the *previous* commit's finished
   run.

   ```
   SHA=$(git rev-parse HEAD)
   gh run list --commit "$SHA" --json databaseId,status,conclusion
   gh run watch <id> --exit-status        # never piped: a pipe reports the last command's status
   ```

   Report the pull request's link and the conclusion for that SHA. Then stop: the assessment and the merge are not
   the writer's.

## Releasing

Nothing is released, and no version is agreed. A release waits for the owner's word for that version, and it is the
one thing here that does. It goes to Maven Central as one signed archive, and once published it is permanent. A minor
or major version is the project's: every port releases it together, each by its own steps, under the rules of the
hub's `docs/releasing.md`. A patch is this port's own. Only Gradle's own plugins take part; the upload is `curl`.
There is no release workflow, and the repository holds no secret.

1. A pull request, the release change, sets `version` in `build.gradle.kts` to the release, once the owner has agreed
   it. It heads the changelog's `## Unreleased` section with the version and the day, `## <version> - <day>`, and
   gives the README the coordinates with that version. `SUITE_PIN` is already the hub commit tagged `vMAJOR.MINOR.0`.
2. CI is green for the release change's merge commit on `main`, matched by its SHA, and that commit, and no other, is
   tagged `v<version>`, on the owner's word.
3. `./gradlew centralBundle`, on that tag, makes `build/central/ltr8-http-structuredfields-<version>-central-bundle.zip`:
   the jars, the POM and the module metadata, each with its signature and checksums. It refuses a version left unset
   and a snapshot. The signer is the `gpg` on the path, or a key passed ascii-armoured in
   `ORG_GRADLE_PROJECT_signingKey` with its passphrase in `ORG_GRADLE_PROJECT_signingPassword`.
4. `scripts/upload-central-bundle.sh <the zip>` uploads it, with a Central Portal user token in
   `CENTRAL_TOKEN_USERNAME` and `CENTRAL_TOKEN_PASSWORD`. Maven Central validates the bundle and holds it.
5. The owner publishes the held deployment in the Central Portal. Nothing else publishes it.
6. A pull request sets `version` to the next snapshot and opens a new `## Unreleased` section in the changelog.

## Conventions

- Java 21, and runtime dependencies of the ltr8 family alone; JUnit (Jupiter) for tests only.
- **A comment says why, never what.** The code says what it does and a test's name says what must hold. A comment
  earns its place with the invariant a reader would break or the reason the obvious alternative is wrong. Present
  tense, current contract: no dates, no "used to", no "no longer". An edit deletes the comments it makes untrue.
- Public API (the exported package) is the one place a comment says what: what a caller may pass and what comes back.
  Javadoc and the README describe RFC 9651 in words that read without it.
- A behaviour is pinned by a test that asserts results exactly, and a fix's test is shown to fail without the fix.
- Lines are at most 125 characters, comments and code.
- No literal control, BOM, NEL, LS or PS character and no lone surrogate in source or tests: `\uXXXX` escapes.
- Every jar carries `LICENSE` and `NOTICE` in its `META-INF`. `LICENSE` is the one every ltr8 repository carries.
- No emoji, and no `/shipit` skill: the checks before a pull request are the section above.

## Invariants

Each is easy to break silently; the test that holds it is named.

- Every case of the hub's suite passes, through every entry point, and the reader fails a planted wrong answer of each
  kind: `HubVectorsTest`.
- The reading agrees with an oracle written from §4.2 alone, on generated and mutated texts: `OracleTest`.
- Each bound of a bare item the imports read is read at it and refused past it, and each row of the map from an
  import's refusal is reached from a text, with no cause kept: `ImportsTest`.
- Each reason of a read is given at its index, whole, over a range and over a sequence that is no `String`:
  `SyntaxReasonTest`.
- A value is refused as it is made where §4.1 could not write it, and written as §4.1 does; a Decimal is rounded
  as it is made, in a time that does not grow with the `BigDecimal` given: `ValueTest`, `RoundTripTest`.
- The length is judged before the text, at the default and the ceiling, and a refusal holds nothing of the text:
  `ParserOptionsTest`, `ImportsTest`.
- The public surface, the module's exports and requires, and the sealed kinds are exactly those listed:
  `PublicSurfaceTest`.
