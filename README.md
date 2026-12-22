# CoffeeBarista

CoffeeBarista is a Minecraft mod that combines cozy farming and café building, deep specialty-coffee simulation, and optional industrial automation. Players can make a decent cup with simple equipment. Better growing conditions, careful processing, and precise brewing produce a noticeably better cup.

This is **0.1.0-alpha**, the first playable tier: one manual method per production stage, all obtainable in survival. Expect balance changes, and back up your worlds.

## From seed to cup

The in-game **Coffee Guide** walks through every step: craft it from Paper and Wheat Seeds (or coffee beans), then use it to open an illustrated book with the recipes and what to do at each step.

1. **Find** wild coffee shrubs and break them for starter beans: Arabica grows in plains, forests and jungles, Robusta in jungles and swamps.
2. **Grow** the beans on good soil with water and light. Shrubs are perennial and fruit again and again; better spots give bigger, better crops.
3. **Dry** ripe cherries on a drying rack in the sun, then **hull** them in the crafting grid into green coffee.
4. **Roast** green coffee in a roasting pan over heat (a campfire, soul campfire or magma block; fire and lava scorch the beans) until it is as light or dark as you want, but not burnt.
5. **Grind** the roasted beans in a hand grinder, coarse, medium or fine.
6. **Brew** in a Chemex-style carafe brewer: put a paper filter in first, then ground coffee, then water, fill coffee cups, and **drink**. A well-made cup gives a short boost; a sour, bitter or weak one doesn't.

Every step carries the batch's quality forward, and tooltips show what each step did. Hold Shift for the full details, or turn on **Always Show Full Tooltips** under **Display** in the CoffeeBarista settings. The CoffeeBarista advancement tab walks you through the whole chain. Hoppers can load and empty every station.

## Versions

| | Version |
| --- | --- |
| Minecraft | 1.21.1 |
| NeoForge | 21.1.224 or newer |
| Java | 21 |

These come from [`gradle.properties`](gradle.properties).

## Building and running

Building needs a JDK 21 (Gradle resolves the toolchain itself). The Gradle wrapper (9.2.1) cannot run on JDK 27 or newer, so point `JAVA_HOME` at a JDK 25 or older first:

```sh
export JAVA_HOME=/path/to/jdk-25   # Gradle itself; the build uses a JDK 21 toolchain
chmod +x gradlew                 # once, if gradlew isn't executable

./gradlew build                  # compile and package the jar into build/libs
./gradlew runClient              # launch the game with the mod
./gradlew runServer              # dedicated server (--nogui)
./gradlew runGameTestServer      # run all in-world gametests, then exit (exits 0 even if tests fail)
tools/ci/gametests.sh            # the same, but fails unless every gametest passed (what CI runs)
./gradlew runData                # regenerate the JSON in src/generated/resources from src/datagen (commit the result)
./gradlew test                   # mod unit tests (codecs, tooltips, the en_us.json text style check)
./gradlew :simulation:test       # simulation unit tests, without Minecraft
./gradlew :simulation:explore    # balance explorer: charts of the current rules in simulation/build/explore/index.html
./gradlew --refresh-dependencies # fix missing or stale libraries
```

The finished jar (`coffeebarista-<version>+mc1.21.1.jar`) goes into `mods/` of a NeoForge 21.1 installation. This is the 1.21.1 port of the mod; the `master` branch is the Minecraft 26.3 version.

In `runClient` and `runServer` (never the released jar), `/coffeebarista dev ...` gives coffee with chosen quality, sets a plant's stage or genetics, and finishes a station's work, for fast playtesting; see [`promo/FILMING.md`](promo/FILMING.md).

## Contributing

Contributions are welcome; start with [`CONTRIBUTING.md`](CONTRIBUTING.md). [`CLAUDE.md`](CLAUDE.md) describes the architecture and testing, and [`ROADMAP.md`](ROADMAP.md) the plans. Report problems at [the issue tracker](https://github.com/Supersmasher149/coffeebarista/issues), and security problems as described in [`SECURITY.md`](SECURITY.md). Everyone taking part follows the [Code of Conduct](CODE_OF_CONDUCT.md). See [`ACCESSIBILITY.md`](ACCESSIBILITY.md) for what helps and what is still missing for players with accessibility needs. Porting to Minecraft 1.21.1: [`tools/port/README.md`](tools/port/README.md).

Maintainers cutting a release: [`tools/release/README.md`](tools/release/README.md) (a dry-run-by-default script and the checklist).

## License

CoffeeBarista, code and art alike, is licensed under the [GNU Lesser General Public License v3.0](COPYING.LESSER) only (`LGPL-3.0-only`), which builds on the [GNU General Public License v3.0](COPYING). You may use, modify and redistribute it, and include it in modpacks; changes to its files that you distribute must stay under the same license.

`TEMPLATE_LICENSE.txt` is the MIT license of the NeoForge MDK template files this project started from, not of the mod.
