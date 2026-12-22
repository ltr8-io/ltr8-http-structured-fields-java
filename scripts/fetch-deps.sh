#!/usr/bin/env bash
# Brings the ltr8 libraries this library imports and that are not yet released into .deps/: each
# port's repository at the commit DEPENDENCY_PINS names, as .deps/<repository>/, and that commit as
# .deps/<repository>.pin, which settings.gradle.kts holds to DEPENDENCY_PINS before it includes the
# build. Gradle builds each as part of this one, and nothing is published anywhere.
#
# A repository comes from its clone beside this one, where the clones are sorted by kind, when the
# clone holds the commit, read from the commit and never from its working tree; and otherwise from
# GitHub, with no token. A repository already at its pin is left alone; any other is replaced whole.
# On failure the repository being fetched stays as it was, and nothing half-fetched is left.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEPS="$ROOT/.deps"
PINS="$ROOT/DEPENDENCY_PINS"

fail() {
  echo "fetch-deps: $*" >&2
  exit 1
}

[ -f "$PINS" ] || fail "there is no DEPENDENCY_PINS in $ROOT"
mkdir -p "$DEPS"

stage=""
trap '[ -n "$stage" ] && rm -rf "$stage"' EXIT

while read -r repository pin rest; do
  [ -n "${repository:-}" ] || continue
  [[ "$repository" =~ ^ltr8-[a-z0-9-]+-java$ ]] || fail "DEPENDENCY_PINS names no port of the family: '$repository'"
  [[ "${pin:-}" =~ ^[0-9a-f]{40}$ ]] || fail "DEPENDENCY_PINS does not hold one commit for $repository: '${pin:-}'"
  [ -z "${rest:-}" ] || fail "DEPENDENCY_PINS holds more than a repository and a commit on the line of $repository"

  target="$DEPS/$repository"
  if [ -d "$target" ] && [ -f "$target.pin" ] && [ "$(cat "$target.pin")" = "$pin" ]; then
    echo "fetch-deps: $repository is already at $pin"
    continue
  fi

  # Staged beside the target, on the same file system, so that the new tree takes its place by a rename.
  stage="$(mktemp -d "$DEPS/.$repository.XXXXXX")"
  mkdir "$stage/tree"
  # The archive is written to a file and unpacked from it. In a pipe, macOS's tar stops reading at the end of the
  # archive, and a writer that is not done with its padding is then ended by SIGPIPE.
  archive="$stage/archive"
  clone="$ROOT/../$repository"

  if git -C "$clone" cat-file -e "$pin^{commit}" 2>/dev/null; then
    echo "fetch-deps: taking $repository at $pin from $clone"
    git -C "$clone" archive --format=tar --output="$archive" "$pin" \
      && tar -xf "$archive" -C "$stage/tree" \
      || fail "could not read $repository at $pin from $clone"
    tree="$stage/tree"
  else
    url="https://codeload.github.com/ltr8-io/$repository/tar.gz/$pin"
    echo "fetch-deps: taking $repository at $pin from $url"
    curl --fail --silent --show-error --location --retry 3 --output "$archive" "$url" \
      || fail "could not fetch $repository at $pin from GitHub"
    # macOS's tar unpacks an archive that lacks its last few octets, and gzip refuses it.
    gzip -t "$archive" && tar -xzf "$archive" -C "$stage/tree" \
      || fail "the archive of $repository at $pin from GitHub is cut short"
    # The tarball's one top directory is the repository's name and the commit.
    tree="$stage/tree/$repository-$pin"
  fi

  [ -f "$tree/settings.gradle.kts" ] || fail "$repository at $pin holds no settings.gradle.kts"

  rm -rf "$target" "$target.pin"
  mv "$tree" "$target"
  printf '%s\n' "$pin" > "$target.pin"
  rm -rf "$stage"
  stage=""
  echo "fetch-deps: $repository is at $pin"
done < <(grep -v '^[[:space:]]*\(#\|$\)' "$PINS")
