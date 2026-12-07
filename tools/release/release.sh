#!/usr/bin/env bash
# Release helper for CoffeeBarista. Run with no flags it only checks, builds and PRINTS what a release would do.
# Nothing is tagged, released or uploaded unless you pass --tag, --github-release or --upload, and each of those
# asks for confirmation first. See tools/release/README.md for the checklist.
#
# Usage: tools/release/release.sh [--tag] [--github-release] [--upload] [--no-build] [--any-branch] [-h]
set -uo pipefail

cd "$(dirname "$0")/../.."

usage() {
  sed -n '2,/^set -uo/p' "$0" | sed '$d' | sed 's/^# \{0,1\}//'
  cat <<'USAGE'

  --tag             create the annotated git tag locally, then (separately confirmed) push it to origin
  --github-release  create a DRAFT GitHub release with the changelog section and the jar, via gh
  --upload          upload the jar to Modrinth and CurseForge (needs MODRINTH_TOKEN, CURSEFORGE_TOKEN and the
                    project ids in gradle.properties)
  --no-build        dry run only: reuse build/libs instead of running the build and gametests
  --any-branch      dry run only: skip the master / mc/1.21.1 branch check (for trying the script out)
  -h, --help        this text

The steps run in this order when several flags are given: tag, GitHub release, upload.
USAGE
}

do_tag=0 do_gh=0 do_upload=0 no_build=0 any_branch=0
for arg in "$@"; do
  case "$arg" in
    --tag) do_tag=1 ;;
    --github-release) do_gh=1 ;;
    --upload) do_upload=1 ;;
    --no-build) no_build=1 ;;
    --any-branch) any_branch=1 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "error: unknown option '$arg'" >&2; usage >&2; exit 2 ;;
  esac
done
publishing=$(( do_tag + do_gh + do_upload ))
if [ "$publishing" -gt 0 ] && { [ "$no_build" = 1 ] || [ "$any_branch" = 1 ]; }; then
  echo "error: --no-build and --any-branch are for dry runs only; drop them to publish" >&2
  exit 2
fi

die() { echo "error: $*" >&2; exit 1; }
step() { printf '\n== %s ==\n' "$*"; }

# Asks y/N; anything but y (including no terminal) is a no.
confirm() {
  local reply
  printf '%s [y/N] ' "$1"
  read -r reply || { echo; return 1; }
  [ "$reply" = y ] || [ "$reply" = Y ] || [ "$reply" = yes ]
}

prop() { # prop <key>: value from gradle.properties, empty when unset
  grep -E "^[[:space:]]*$1[[:space:]]*=" gradle.properties | tail -n1 | cut -d= -f2- | sed 's/^[[:space:]]*//;s/[[:space:]]*$//'
}

# ---------------------------------------------------------------- 1. checks
step "1. Checks"
git rev-parse --git-dir >/dev/null 2>&1 || die "not a git repository"
[ -z "$(git status --porcelain)" ] || { git status --short >&2; die "the working tree is not clean; commit or stash first"; }
branch=$(git rev-parse --abbrev-ref HEAD)
case "$branch" in
  master) port=0 ;;
  mc/1.21.1) port=1 ;;
  *) if [ "$any_branch" = 1 ]; then port=0; echo "note: on '$branch' (--any-branch), treated as master"
     else die "on branch '$branch'; releases are built from master or mc/1.21.1"; fi ;;
esac
echo "branch: $branch, tree clean"

version=$(prop mod_version); [ -n "$version" ] || die "mod_version is missing from gradle.properties"
mod_id=$(prop mod_id); mc_version=$(prop minecraft_version); neo_version=$(prop neo_version)
[ -n "$mod_id" ] && [ -n "$mc_version" ] || die "mod_id or minecraft_version is missing from gradle.properties"
loader=$(prop release_loader); loader=${loader:-neoforge}
if [ "$port" = 1 ]; then tag="v${version}+mc${mc_version}"; else tag="v${version}"; fi
echo "version: $version (Minecraft $mc_version, $loader), tag: $tag"

section=$(awk -v v="$version" '
  /^## / { if (found) exit; if ($2 == v) { found = 1; next } }
  found { print }' CHANGELOG.md | sed -e :a -e '/^\n*$/{$d;N;ba' -e '}' | sed '/./,$!d')
[ -n "$section" ] || die "CHANGELOG.md has no '## $version' section (or it is empty)"
echo "changelog: '## $version' found, $(printf '%s\n' "$section" | wc -l) lines"

if [ "$publishing" -gt 0 ]; then
  git fetch --quiet origin || die "git fetch origin failed"
  [ "$(git rev-parse HEAD)" = "$(git rev-parse "origin/$branch" 2>/dev/null || echo none)" ] \
    || die "HEAD is not the same commit as origin/$branch; push or pull first so the release matches what is published"
  echo "HEAD matches origin/$branch"
fi

# ---------------------------------------------- preconditions for the flags
if [ "$do_gh" = 1 ]; then
  command -v gh >/dev/null || die "--github-release needs the gh CLI"
fi
modrinth_id=$(prop modrinth_project_id); curseforge_id=$(prop curseforge_project_id)
if [ "$do_upload" = 1 ]; then
  missing=()
  [ -n "${MODRINTH_TOKEN:-}" ] || missing+=("environment variable MODRINTH_TOKEN")
  [ -n "${CURSEFORGE_TOKEN:-}" ] || missing+=("environment variable CURSEFORGE_TOKEN")
  [ -n "$modrinth_id" ] || missing+=("modrinth_project_id in gradle.properties")
  [ -n "$curseforge_id" ] || missing+=("curseforge_project_id in gradle.properties")
  if [ "${#missing[@]}" -gt 0 ]; then
    printf 'error: --upload cannot run, missing:\n' >&2; printf '  - %s\n' "${missing[@]}" >&2
    echo "(the projects must exist first; see tools/release/README.md)" >&2
    exit 1
  fi
  command -v curl >/dev/null && command -v jq >/dev/null || die "--upload needs curl and jq"
fi

# ----------------------------------------------------- 2. build, tests, jar
step "2. Build, gametests, jar"
# The port's gradle version (and so its jar name and Modrinth version number) carries +mc<minecraft version>.
if [ "$port" = 1 ]; then jar_version="${version}+mc${mc_version}"; else jar_version="$version"; fi
jar="build/libs/${mod_id}-${jar_version}.jar"
if [ "$no_build" = 1 ]; then
  echo "(--no-build: skipping the build and the gametests; using $jar as it is)"
else
  if [ -z "${JAVA_HOME:-}" ] && ! command -v java >/dev/null 2>&1; then
    die "no JAVA_HOME and no java on PATH; set JAVA_HOME to a JDK 25 or older (see README.md)"
  fi
  ./gradlew build --console=plain || die "./gradlew build failed"
  if [ -x tools/ci/gametests.sh ]; then
    tools/ci/gametests.sh build/gametests.log || die "the gametests failed (see build/gametests.log)"
  else
    mkdir -p build
    ./gradlew runGameTestServer --console=plain 2>&1 | tee build/gametests.log
    grep -Eq 'All [0-9]+ required tests passed' build/gametests.log \
      || die "the gametest log has no 'All N required tests passed' (see build/gametests.log)"
  fi
fi
[ -f "$jar" ] || die "$jar not found after the build"
echo
echo "jar: $jar ($(du -h "$jar" | cut -f1))"
unzip -l "$jar"
checksum=$(sha256sum "$jar")
echo "sha256: $checksum"
sums="build/libs/SHA256SUMS"
( cd build/libs && sha256sum "$(basename "$jar")" ) > "$sums"

# ------------------------------------------------------------ plan values
case "$version" in
  *-alpha*|*alpha.*) channel=alpha; prerelease=1 ;;
  *-beta*|*beta.*|*-rc*) channel=beta; prerelease=1 ;;
  *) channel=release; prerelease=0 ;;
esac
title="${mod_name:-$(prop mod_name)} ${version}"
[ "$port" = 1 ] && title="$title for Minecraft $mc_version"
notes_file=$(mktemp); printf '%s\n' "$section" > "$notes_file"
trap 'rm -f "$notes_file"' EXIT

# ----------------------------------------------------------- 3. the plan
step "3. What this release does"
mode="DRY RUN (nothing below happens)"
[ "$publishing" -gt 0 ] && mode="PUBLISHING: asks before each step"
echo "mode: $mode"
echo
echo "a) Tag ${tag}$( [ "$do_tag" = 1 ] && echo '   [--tag given]' )"
echo "   git tag -a '$tag' -m '$title' HEAD   ($(git rev-parse --short HEAD) on $branch)"
echo "   git push origin '$tag'"
echo
echo "b) GitHub release, draft$( [ "$do_gh" = 1 ] && echo '   [--github-release given]' )"
echo "   gh release create '$tag' --draft$( [ "$prerelease" = 1 ] && echo ' --prerelease') --verify-tag --title '$title' --notes-file <changelog section> '$jar' '$sums'"
echo "   notes (CHANGELOG.md, '## $version'):"
printf '%s\n' "$section" | sed 's/^/     | /'
echo
echo "c) Uploads$( [ "$do_upload" = 1 ] && echo '   [--upload given]' )"
state() { if [ -n "$1" ]; then echo set; else echo "NOT SET"; fi; }
echo "   file: $jar    release type: $channel    game version: $mc_version    loader: $loader"
echo "   Modrinth:   POST https://api.modrinth.com/v2/version   project id ($(state "$modrinth_id")), MODRINTH_TOKEN ($(state "${MODRINTH_TOKEN:-}"))"
echo "   CurseForge: POST https://minecraft.curseforge.com/api/projects/${curseforge_id:-<id>}/upload-file   project id ($(state "$curseforge_id")), CURSEFORGE_TOKEN ($(state "${CURSEFORGE_TOKEN:-}"))"
echo "               game version ids for '$mc_version' and the loader are looked up from the CurseForge API first"
if [ "$publishing" -eq 0 ]; then
  echo
  echo "Dry run finished. Pass --tag, --github-release and/or --upload to do those steps."
  exit 0
fi

# ---------------------------------------------------------------- 4. do it
if [ "$do_tag" = 1 ]; then
  step "Tag"
  if git rev-parse -q --verify "refs/tags/$tag" >/dev/null; then die "tag $tag already exists locally"; fi
  if [ -n "$(git ls-remote --tags origin "refs/tags/$tag")" ]; then die "tag $tag already exists on origin"; fi
  if confirm "Create tag $tag on $(git rev-parse --short HEAD)?"; then
    git tag -a "$tag" -m "$title" HEAD || die "git tag failed"
    echo "created $tag locally"
    if confirm "Push tag $tag to origin?"; then
      git push origin "refs/tags/$tag" || die "git push failed"
    else echo "not pushed (git push origin $tag when ready)"; fi
  else echo "skipped"; fi
fi

if [ "$do_gh" = 1 ]; then
  step "GitHub release (draft)"
  git rev-parse -q --verify "refs/tags/$tag" >/dev/null || die "tag $tag does not exist; run with --tag first"
  [ -n "$(git ls-remote --tags origin "refs/tags/$tag")" ] || die "tag $tag is not on origin; push it first (--tag)"
  if confirm "Create the draft GitHub release for $tag with $jar?"; then
    args=(release create "$tag" --draft --verify-tag --title "$title" --notes-file "$notes_file")
    [ "$prerelease" = 1 ] && args+=(--prerelease)
    gh "${args[@]}" "$jar" "$sums" || die "gh release create failed"
    echo "draft created; review and publish it on GitHub"
  else echo "skipped"; fi
fi

if [ "$do_upload" = 1 ]; then
  step "Uploads"
  fname=$(basename "$jar")
  if confirm "Upload $fname to Modrinth (project $modrinth_id, $channel, Minecraft $mc_version, $loader)?"; then
    data=$(jq -n --arg name "$title" --arg num "$jar_version" --arg log "$section" --arg gv "$mc_version" \
      --arg loader "$loader" --arg type "$channel" --arg pid "$modrinth_id" --arg fn "$fname" \
      '{name:$name, version_number:$num, changelog:$log, dependencies:[], game_versions:[$gv], version_type:$type,
        loaders:[$loader], featured:false, project_id:$pid, file_parts:[$fn], primary_file:$fn}')
    curl --fail-with-body -sS https://api.modrinth.com/v2/version \
      --config <(printf 'header = "Authorization: %s"\n' "$MODRINTH_TOKEN") \
      -A "coffeebarista-release-script" \
      --form-string "data=$data" -F "$fname=@$jar;type=application/java-archive" \
      || die "the Modrinth upload failed"
    echo; echo "uploaded to Modrinth"
  else echo "Modrinth skipped"; fi

  if confirm "Upload $fname to CurseForge (project $curseforge_id, $channel, Minecraft $mc_version, $loader)?"; then
    versions=$(curl --fail-with-body -sS https://minecraft.curseforge.com/api/game/versions \
      --config <(printf 'header = "X-Api-Token: %s"\n' "$CURSEFORGE_TOKEN")) || die "could not read CurseForge game versions"
    cf_loader=$(case "$loader" in neoforge) echo NeoForge ;; forge) echo Forge ;; fabric) echo Fabric ;; *) echo "$loader" ;; esac)
    ids=$(jq -c --arg mc "$mc_version" --arg ld "$cf_loader" \
      '[ (.[] | select(.name == $mc) | .id), (.[] | select(.name == $ld) | .id) ]' <<<"$versions")
    [ "$(jq length <<<"$ids")" -ge 2 ] || die "CurseForge does not list game version '$mc_version' and loader '$cf_loader' (got $ids)"
    meta=$(jq -n --arg log "$section" --arg name "$title" --arg type "$channel" --argjson gv "$ids" \
      '{changelog:$log, changelogType:"markdown", displayName:$name, gameVersions:$gv, releaseType:$type}')
    curl --fail-with-body -sS "https://minecraft.curseforge.com/api/projects/${curseforge_id}/upload-file" \
      --config <(printf 'header = "X-Api-Token: %s"\n' "$CURSEFORGE_TOKEN") \
      --form-string "metadata=$meta" -F "file=@$jar;type=application/java-archive" \
      || die "the CurseForge upload failed"
    echo; echo "uploaded to CurseForge"
  else echo "CurseForge skipped"; fi
fi
