# Port sync helper

`mc/1.21.1` is the Minecraft 1.21.1 port of `master` (which is on 26.3). Master keeps moving;
`status.py` says which of its commits the port has not carried yet and how to carry each one.

## Workflow

1. `git fetch origin`, then on the `mc/1.21.1` branch run

   ```sh
   python3 tools/port/status.py          # add --json for other tools, --all to show master-only commits
   ```

   It lists master's pending commits, oldest first, with their files sorted into:

   | Group | Files | What to do |
   | --- | --- | --- |
   | copies as is | `simulation/**`, docs, design, promo, tools, textures and other non-JSON resources | cherry-pick |
   | port by the table | Java under `src/main`, `src/test`, `src/gametest`, `src/datagen` | port by hand |
   | check data formats | JSON under `src/*/resources` (data, assets, lang, fixtures) | port by hand, the formats differ. `src/generated` is never copied: port the providers in `src/datagen`, then run `./gradlew runData` on the port |
   | master-only | `gradle.properties`, `build.gradle`, `gradle/`, `.github/`, the mods.toml template | leave alone |
   | not sorted | anything else | look at it by hand |

2. A commit with only copy-as-is files: `git cherry-pick -x <sha>`. `-x` records where it came from.
   `CLAUDE.md`, `README.md` and `AGENTS.md` differ on the port branch, so expect a conflict there and keep both sides.
3. Any other commit: port it by hand, following the differences table in `CLAUDE.md` on the
   `mc/1.21.1` branch, section "The 1.21.1 port". Take its `simulation/**` and docs files
   with `git checkout <sha> -- <paths>` if they come in the same commit.
4. End every port commit's message with a trailer naming the master commit it carries:

   ```
   Ported-From: <full master sha>
   ```

   A commit that carries several master commits gets one trailer line each. Cherry-picks made
   with `-x` are recognised too, through their `(cherry picked from commit ...)` line.
5. Run the status again; it should shrink. Master-only commits are hidden unless you pass `--all`.

## How "carried" is decided

Everything up to the branch point (master commits that are ancestors of the port branch) counts as
carried. After that, a master commit is carried when a commit only on the port branch has, in
order: a `Ported-From:`/`cherry picked from` trailer naming it, the same patch-id (a clean
cherry-pick without `-x`), or the same subject line. The existing port commits carry no trailers
yet, so the branch point is what counts today.

Options: `--master <ref>` and `--port <ref>` (defaults `master` and `mc/1.21.1`; the `origin/`
copy is used when it is ahead of the local branch).
