# Contributing to CoffeeBarista

Thanks for wanting to help. Bug reports, ideas, translations, textures, docs and code are all welcome.

By taking part you agree to follow the [Code of Conduct](CODE_OF_CONDUCT.md).

## Reporting bugs and suggesting features

Use the [issue tracker](https://github.com/Supersmasher149/coffeebarista/issues); the forms ask for what we need. Search first in case it is already reported. Report security problems privately, as described in [SECURITY.md](SECURITY.md). Accessibility problems are bugs too; see [ACCESSIBILITY.md](ACCESSIBILITY.md).

For larger changes, open an issue to talk it over before writing code. [ROADMAP.md](ROADMAP.md) shows where the mod is heading, and the design pillars at the end of [CLAUDE.md](CLAUDE.md) are the test for whether an idea fits.

## Setting up

You need a JDK 21 for this 1.21.1 port (Gradle fetches it if it can). The Gradle wrapper cannot run on JDK 27 or newer, so point `JAVA_HOME` at JDK 25 or older. The [README](README.md#building-and-running) lists the commands. The ones you will use most:

```sh
./gradlew build                  # compile, test and package the jar (what CI runs)
./gradlew runClient              # launch the game with the mod
./gradlew :simulation:test       # rule tests, no Minecraft needed
./gradlew test                   # mod unit tests (codecs, tooltips)
./gradlew runGameTestServer      # in-world gametests, then exit
```

[CLAUDE.md](CLAUDE.md) describes the architecture in detail: how the `:simulation` rules, the mod code and the registries fit together, and how to add a station, species or recipe. Read the section for the stage you are changing.

## Making a change

1. Fork the repository and branch from `master`.
2. Keep each pull request to one change. Small ones are reviewed faster.
3. Add tests. Rules go in `simulation/src/test/java`; in-world behaviour gets a gametest in `src/gametest/java`. New saved data needs a fixture so older saves keep loading.
4. Run `./gradlew build`, and `./gradlew runGameTestServer` if you touched in-world behaviour. Check the log for data loading errors.
5. Open a pull request using the template and say what you tested.

Things that are easy to miss:

- **Don't hand-edit** `src/generated/resources`, or the plant and item textures that `tools/textures/generate.py` draws. Change the generator and rerun it.
- **Client-only code** (anything touching `net.minecraft.client`) goes in `CoffeeBaristaClient` or other client-only classes, or dedicated servers crash.
- **Player-facing text** goes in `en_us.json` in one voice: plain words, British spelling, and messages that say what to do next. The rules are under "Player-facing text" in `CLAUDE.md`.
- **Performance matters.** Anything that ticks must stay cheap on large farms. The `many_plants_and_stations_tick_quickly` gametest logs a `Tick cost:` line to check.

## Commit messages

Write a short summary line in the imperative ("Add a filter tag", not "Added"), then a body explaining why if it isn't obvious.

## Licence

CoffeeBarista, code and art, is licensed under [`LGPL-3.0-only`](COPYING.LESSER). By submitting a contribution you agree that it is licensed the same way. Only submit work that is yours, or that you have the right to contribute under that licence, and say so in the pull request if it includes someone else's.
