# CoffeeBarista: getting it out there

Written 2026-12-04, updated 2026-12-05. Status now: all 25 MVP tasks are done and the version is `0.1.0-alpha`. The whole loop works, from wild beans to a drunk cup, with hoppers on every station, Shift tooltips, an advancement tutorial and a recipe book, all covered by about 210 automated tests (138 unit tests, 71 in-world gametests). Still open before anyone outside sees it: nobody has played it in the game client yet, the textures are placeholders, and the names aren't claimed. The license is decided: LGPL-3.0-only.

**The one rule:** hype comes from footage, and right now there is none. Every step below starts from "can I show a 10-second clip of this?"

---

## Phase 0: make it showable (this week)

Blockers. Do these before anyone outside sees it.

- [x] **Launch the client** (`./gradlew runClient`) and play from seed to a drunk cup. Fix anything ugly. *Done: playtested from wild beans to a cup; the notes led to the timing retune, plains and forest Arabica, and the text polish. Retest the release build once more before tagging.*
- [x] **Hero art.** Most of the textures can stay rough for now, but these five appear in every clip: ripe plant, cherries, drying rack, roasting pan, roasted coffee. Make those good. *Done: drawn by `tools/textures/generate.py`; the brewer is now a Chemex-style carafe.*
- [x] **Remove the template leftovers**: `example_block`, `example_item`, `example_tab`, and "Example mod description." in `neoforge.mods.toml`. *Done: the `example_*` content is gone and the mod has its own description, creative tab and icon.*
- [x] **Version**: change `mod_version` from `1.0.0` to `0.1.0-alpha`. A 1.0 that cannot brew coffee sets the wrong expectations. *Done: `mod_version=0.1.0-alpha` in `gradle.properties`.*
- [x] **License decision.** "All Rights Reserved" is allowed, but modpack makers hesitate to use ARR mods. Either pick an open license (MIT, or LGPL-3.0 to keep forks open) or state on the page that "modpacks: yes, go ahead". *Done: LGPL-3.0-only for the whole mod, code and art (`mod_license`, `COPYING` and `COPYING.LESSER`); the page says modpacks are welcome.*
- [ ] **Claim the name** everywhere today, even if the pages stay empty: Modrinth (as a draft project), CurseForge, a GitHub repo, a Discord server, and one short-form social account (Bluesky/X, plus YouTube Shorts or TikTok).

## Phase 1: build in public (now until the alpha, roughly 4–6 weeks)

Goal: by the time the alpha ships, a few hundred people are waiting for it.

**Clips to record first** (these are the mod's best visual hooks):
1. **Roasting pan on magma**: beans go from green to brown to dark, smoking and popping at first crack. This is the money shot.
2. **Drying rack in the rain**: one rack under a roof stays fine and one in the open goes mouldy. It shows the simulation in a single image.
3. **Loupe on a plant**: the plant's genetics and conditions read out. It shows the depth.
4. **Robusta alone vs. Robusta with a partner**: the lone plant barely fruits. This is real coffee biology, and it is a strong "huh, neat" moment.

**Cadence** (sustainable for one person):
| Where | How often | What |
| --- | --- | --- |
| Discord `#devlog` | Weekly | Short progress note and a screenshot |
| Bluesky/X, Shorts/TikTok | 1–2× a week | One clip, one sentence |
| r/feedthebeast | Every 2–3 weeks, max | A WIP post with a GIF (draft in `devlog-01.md`) |
| r/Minecraft | Once, best clip | Visual only, no wall of text |
| r/Coffee and r/roasting | Once, carefully | The "I made a real coffee sim in Minecraft" angle. Read the subreddit rules first; some don't allow self-promotion. |

**Hooks that cost nothing and fit the design pillars:**
- **"Name the first cultivar."** When cuttings and cultivars arrive in Phase 2, let the Discord vote on a name. People share what they get to name.
- **Real coffee facts.** First crack, Robusta needing a partner, rain ruining natural process drying: each one is true in the real world *and* in the mod. Coffee nerds share this kind of thing.
- **A public roadmap.** Post a cleaned-up version of `ROADMAP.md` (Homestead, then Artisan, then Professional). Espresso machines and cafés in a later phase give people a reason to follow.

## Phase 2: alpha launch (MVP-017 to 019 are done: a player can brew and drink a cup; launch once Phase 0 is finished)

- [ ] Release `0.1.0-alpha` on **Modrinth and CurseForge on the same day**, each with a gallery of 4–6 screenshots and the GIFs (page copy in `modrinth-description.md`).
- [ ] Launch post on r/feedthebeast and Discord, with the clip of a full seed-to-cup run.
- [ ] **Creators:** send a short, personal message to 10–20 small and mid-size YouTubers who cover cozy, farming or food mods. Include a download link, a 30-second clip, and one sentence on why it suits their channel. Small creators reply; big ones usually don't.
- [ ] **Modpack makers:** cozy and farming packs are the natural fit. A clear modpack permission and a stable save format (which you already have tests for) make the mod easy to say yes to.

## Phase 3: keep them (after launch)

- A changelog with a GIF on every update. Small and frequent beats big and rare.
- A feedback channel in Discord. Thank people by name in the changelog when their report gets fixed.
- Community events that suit the mod: a "best coffee farm" build contest, or a "highest quality cup" challenge with loupe screenshots as proof.

---

## Decisions only you can make

1. License: decided, LGPL-3.0-only for code and art.
2. Display name: decided, "CoffeeBarista" everywhere in the game (mods list, creative tab, advancement tab, settings).
3. Will you show your face or voice, or post clips only? Clips only works fine.
4. Announce now with the WIP, or wait until the client has been play-tested? I recommend waiting the few days it takes to finish Phase 0.
