# Releasing CoffeeBarista

`tools/release/release.sh` checks, builds and **prints** what a release would do. It never tags, releases or uploads
unless you pass `--tag`, `--github-release` or `--upload`, and it asks `[y/N]` before each of those (no terminal, no
answer or anything but `y` means no).

```sh
export JAVA_HOME=/path/to/jdk-25            # the Gradle wrapper needs a JDK 25 or older
tools/release/release.sh                    # dry run: checks, build, gametests, jar listing, the plan
tools/release/release.sh --tag              # create v<version> (confirm), then push it (confirm)
tools/release/release.sh --github-release   # draft GitHub release with the changelog and jar (confirm)
tools/release/release.sh --upload           # Modrinth and CurseForge, one confirmation each
```

Flags can be combined; the order is always tag, GitHub release, upload. Needs `git`, `unzip`, `sha256sum`, `awk`; `gh`
for `--github-release`; `curl` and `jq` for `--upload`.

## What it does

1. **Checks** (always): the tree is clean and the branch is `master` (or `mc/1.21.1` for the port); `mod_version` is
   read from `gradle.properties` and `CHANGELOG.md` must have a `## <version>` section, which becomes the release notes.
   With a publishing flag it also fetches and requires `HEAD` to equal `origin/<branch>`.
2. **Build** (always): `./gradlew build` (unit tests included), then `tools/ci/gametests.sh` (fails unless the log has
   "All N required tests passed"). Then it lists the jar's contents and prints its SHA-256; `build/libs/SHA256SUMS` is
   written next to the jar.
3. **Plan**: the tag, the draft GitHub release command with the changelog section, and the upload requests, with
   release type, game version and loader.

| | `master` | `mc/1.21.1` |
|---|---|---|
| tag | `v<version>` | `v<version>+mc1.21.1` (the Minecraft version from that branch's `gradle.properties`) |
| jar and Modrinth `version_number` | `<version>` | `<version>+mc1.21.1`, so the two builds are told apart |
| game version | `minecraft_version` | `minecraft_version` |
| loader | `release_loader` (`neoforge`) | same |

A version ending in `-alpha`, `-beta` or `-rc` is a pre-release on GitHub and an `alpha` / `beta` release type on
Modrinth and CurseForge; anything else is `release`.

For trying the script out on another branch: `--any-branch` skips the branch check and `--no-build` reuses
`build/libs`. Both are refused together with a publishing flag.

## Uploads: tokens and project ids

Uploads use the Modrinth and CurseForge HTTP APIs directly (no Gradle plugin, so the build is untouched).

- Tokens come from the environment, never from a file: `MODRINTH_TOKEN`, `CURSEFORGE_TOKEN`.
- Project ids are in `gradle.properties`: `modrinth_project_id`, `curseforge_project_id`. They are empty until the
  projects exist. On the port branch they are the same projects (a different file of the same project), so set them
  on both branches.
- Missing tokens or ids are an error **only with `--upload`**, listed together, before the build starts. A dry run
  just shows them as `NOT SET`.
- CurseForge wants numeric game version ids; the script looks up the ones named like `minecraft_version` and the loader
  (`NeoForge`) from the CurseForge API right before uploading, and stops if either is missing.

## Checklist

1. **Playtest** the build in `./gradlew runClient`: the whole chain from wild shrub to a cup, in a fresh world, and
   load a world saved by the previous release.
2. **Update the changelog**: add or finish the `## <version>` section in `CHANGELOG.md` and set `mod_version` in
   `gradle.properties`. Commit and push to `master`.
3. **Dry run**: `tools/release/release.sh`. Read the plan: tag, notes, jar contents, checksum, versions.
4. **Tag**: `tools/release/release.sh --tag`.
5. **GitHub release**: `tools/release/release.sh --github-release` creates a draft. Open it on GitHub, check the notes
   and jar, then publish it by hand.
6. **Uploads**: with both tokens exported and both project ids set, `tools/release/release.sh --upload`. Check both
   project pages afterwards.

### The 1.21.1 port

The same, on `mc/1.21.1`, after the `master` release:

1. Merge or port `master`'s changes into `mc/1.21.1` and playtest it on Minecraft 1.21.1.
2. Make sure `CHANGELOG.md` there has the same `## <version>` section (with a note on anything the port lacks) and
   `gradle.properties` has the port's `minecraft_version`, `neo_version`, `release_loader` and the project ids.
3. `git switch mc/1.21.1`, then dry run, `--tag` (creates `v<version>+mc1.21.1`), `--github-release`, `--upload`.

Nothing here is undone by the script: delete a wrong tag with `git tag -d` and `git push origin :refs/tags/<tag>`, and
remove a draft release or an upload on the site.
