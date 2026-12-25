#!/usr/bin/env bash
# Publish the next CLI release from master's head. See docs/CLI_DISTRIBUTION.md.
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$root"
repository=transmute-games/transmute-core
# A change to any of these is worth a new version. The Gradle wrapper and LICENSE count
# because downloads carry them.
release_paths=(packages contracts gradlew gradlew.bat gradle/wrapper LICENSE)

die() {
  echo "release: $*" >&2
  exit 1
}
# Versions come from origin's tags: a tag that exists only here was never published.
cli_tags() {
  git ls-remote --tags --refs origin | sed 's|.*refs/tags/||' |
    { grep -E '^cli-v[0-9]+\.[0-9]+\.[0-9]+$' || true; } | sort -V
}
# The build reads the working tree, so it has to be exactly the commit that gets tagged.
require_released_copy() {
  [[ -z "$(git status --porcelain)" ]] || die "commit or set aside local changes first"
  [[ "$(git rev-parse HEAD)" == "$head" ]] || die "the checked-out commit changed during the run; run again"
}

git fetch --tags origin master
head="$(git rev-parse HEAD)"
[[ "$head" == "$(git rev-parse origin/master)" ]] || die "check out origin/master first"
require_released_copy

tags="$(cli_tags)"
tag="$(git tag --points-at "$head" | { grep -Fx -f <(echo "$tags") || true; } | sort -V | tail -n 1)"
if [[ -z "$tag" ]]; then
  latest="$(echo "$tags" | tail -n 1)"
  if [[ -n "$latest" ]]; then
    changed="$(git diff --name-only "refs/tags/$latest" "$head" -- "${release_paths[@]}")"
    [[ -n "$changed" ]] || die "nothing that calls for a release changed since $latest"
    tag="${latest%.*}.$((${latest##*.} + 1))"
  else
    tag=cli-v1.0.0
  fi
fi

# Asked before the long checks, so a missing gh login or a leftover draft stops the run early.
drafts="$(gh release list --repo "$repository" --limit 1000 --json tagName,isDraft \
  --jq ".[] | select(.tagName == \"$tag\") | .isDraft")"
case "$drafts" in
false)
  echo "release: master's head is already released as $tag"
  exit 0
  ;;
*true*) die "$tag has an unfinished draft; delete it with 'gh release delete $tag --repo $repository' and run again" ;;
esac

bellows verify --repository "$repository" --base origin/master --head HEAD --mode head --profile local

version="${tag#cli-v}"
libs=packages/java/transmute-cli/build/libs
jar="$libs/transmute-cli-$version-all.jar"
flox activate -- ./gradlew clean :transmute-cli:test :transmute-cli:fatJar "-PreleaseVersion=$version"
reported="$(flox activate -- java -jar "$jar" version)"
grep -qxF "Transmute CLI v$version" <<<"$reported" || die "the built CLI does not report version $version"

rm -rf dist-release
mkdir dist-release
cp "$jar" dist-release/transmute-cli.jar
cp packages/java/transmute-cli/bin/transmute packages/java/transmute-cli/bin/transmute.bat LICENSE dist-release/
(
  cd dist-release
  shasum -a 256 ./LICENSE ./transmute ./transmute-cli.jar ./transmute.bat >SHA256SUMS
)
require_released_copy
# gh would attach these files to a tag that already exists, whatever commit it names.
published="$(git ls-remote origin "refs/tags/$tag" "refs/tags/$tag^{}" | tail -n 1 | cut -f1)"
[[ -z "$published" || "$published" == "$head" ]] || die "$tag now names another commit; run again"

echo "release: $tag at $head"
ls -l dist-release
cat dist-release/SHA256SUMS
# GitHub creates the tag only when the release is published, and gh removes its draft
# if an upload fails, so a run that stops leaves no tag behind.
gh release create "$tag" --repo "$repository" --target "$head" --title "Transmute CLI $tag" --generate-notes \
  dist-release/transmute-cli.jar dist-release/transmute dist-release/transmute.bat \
  dist-release/LICENSE dist-release/SHA256SUMS ||
  die "$tag was not published; run this command again"
echo "release: published $tag"
