#!/usr/bin/env bash
#
# Prints a version's release text from CHANGELOG.md.
#
#   .github/release-notes.sh github <version>   the whole section, then how to install
#   .github/release-notes.sh play <version>     its first paragraph on one line, for Play's "What's new"
set -euo pipefail

target="$1"
version="$2"
changelog="${CHANGELOG:-$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)/CHANGELOG.md}"
fail() { echo "release-notes.sh: $1" >&2; exit 1; }

section="$(awk -v heading="## [$version]" '
    index($0, "## [") == 1 { inside = (index($0, heading) == 1); next }
    inside
' "$changelog")"
[ -n "${section//[[:space:]]/}" ] || fail "CHANGELOG.md has no section for $version"

case "$target" in
    github)
        printf '%s\n' "$section"
        cat <<'NOTES'

## Install

Get One Finance from [Google Play](https://play.google.com/store/apps/details?id=com.tantalum.onefinance). The APK below is for installing without Play. It may be signed differently from the Play version, in which case neither can update the other: back up to a file before you switch, because switching means uninstalling first.
NOTES
        ;;
    play)
        text="$(awk '
            !started && /^[[:space:]]*$/ { next }
            /^[[:space:]]*$/ || /^#/ || /^[-*] / { exit }
            { printf "%s%s", (started ? " " : ""), $0; started = 1 }
        ' <<< "$section")"
        [ -n "$text" ] || fail "the section for $version must open with a paragraph for Play"
        length="$(LC_ALL=C.UTF-8; echo "${#text}")"
        [ "$length" -le 500 ] || fail "Play's text for $version is $length characters; the limit is 500"
        printf '%s\n' "$text"
        ;;
    *) fail "unknown target '$target'" ;;
esac
