# For contributors

## Trace one batch

Start with [Quality](Quality) for the player-visible handoff. To change what happens to the coffee, start in `:simulation`. To change how a player, hopper or world event reaches those rules, start in the matching feature package under `src/main/java/com/wally/coffee`. See the repository's [CLAUDE.md](https://github.com/Supersmasher149/coffeebarista/blob/master/CLAUDE.md) for development setup, conventions and full test commands.

## Mastery

### The three layers

1. **Simulation rules.** `:simulation` holds plant growth, drying, roast, grind, brew, extraction and drinking rules. Its runtime code uses the JDK, with no Minecraft classes.
2. **Minecraft integration.** Blocks handle player interactions and visible states. Block entities own station progress and save it. World sampling supplies conditions to the rules. Registries, item handlers and advancement triggers connect the steps to the game.
3. **Serialization.** `PlantCodecs` and `BatchCodecs` translate the simulation's records to saved data and network components. Station entities save their in-progress state separately from the item components they take in and produce.

### The batch component

`CoffeeBatch` is the simulation record behind `coffeebarista:coffee_batch`. Species and source grade follow the batch. Moisture and score change, and later phases attach roast, grind, brew and extraction. Plant genetics and drying history use distinct components.

Use the batch's `with…` methods to derive it at each handoff. They preserve the existing fields. When adding a field, update the record, its builder and copy path, and the full sample in `CoffeeBatchTest`.

### Add a saved field

Use `BatchCodecs.addedLater(name, codec)` for a field introduced after earlier saves. Decode an absent field to the legacy behaviour. Use the `addedLater(streamCodec)` overload where the network field is optional. It writes a presence flag before the value. Add a fixture covering the new saved form and keep the old fixtures so missing fields stay covered.

### Pick the right test

- `./gradlew :simulation:test` checks the rules on their own. Use `--tests` to target a rule or class.
- `./gradlew test` runs the mod's unit tests, including codec fixtures, round trips and tooltip text.
- The `com.wally.coffee.gametest` game tests cover interactions, saves, hoppers, advancements and performance. Run a named test in a development world with `/test run coffeebarista:<name>`, or use `./gradlew runGameTestServer` for the suite.
