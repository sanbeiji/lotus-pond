#!/usr/bin/env bash
set -euo pipefail

# Deploy Lotus Pond Reader web assets to sanbeiji/sanbeiji.github.io (docs/lotus/)
# using the local authenticated GitHub CLI (`gh`) session instead of a CI PAT secret.

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"

if command -v gh >/dev/null 2>&1; then
  GH_BIN="$(command -v gh)"
elif [[ -x /opt/homebrew/bin/gh ]]; then
  GH_BIN="/opt/homebrew/bin/gh"
else
  echo "Error: GitHub CLI ('gh') not found. Install it with 'brew install gh' and run 'gh auth login'." >&2
  exit 1
fi

"$GH_BIN" auth status >/dev/null

RAW_VERSION="${1:-$(git -C "$REPO_ROOT" describe --tags --abbrev=0)}"
VERSION="${RAW_VERSION#v}"
BUILD_DATE="$(date +"%B %d, %Y")"

TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

echo "Deploying Lotus Pond Reader web v${VERSION} (${BUILD_DATE}) to sanbeiji/sanbeiji.github.io:docs/lotus/..."

"$GH_BIN" repo clone sanbeiji/sanbeiji.github.io "$TMP_DIR" -- --depth 1

mkdir -p "$TMP_DIR/docs/lotus"
cp -R "$REPO_ROOT/web/"* "$TMP_DIR/docs/lotus/"

VERSION="$VERSION" BUILD_DATE="$BUILD_DATE" perl -pi -e \
  's/Version [0-9]+\.[0-9]+\.[0-9]+ · Published [A-Za-z0-9, ]*/Version $ENV{VERSION} · Published $ENV{BUILD_DATE}/g' \
  "$TMP_DIR/docs/lotus/index.html"

git -C "$TMP_DIR" add docs/lotus/

if git -C "$TMP_DIR" diff --cached --quiet; then
  echo "Web assets in sanbeiji/sanbeiji.github.io/docs/lotus/ are already up to date."
else
  git -C "$TMP_DIR" commit -m "Deploy Lotus Pond Reader web v${VERSION}"
  git -C "$TMP_DIR" push origin main
  echo "Web deployment complete: https://sanbeiji.com/lotus/"
fi
