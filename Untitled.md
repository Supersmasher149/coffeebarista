Foundation
- [x] MVP-001: NeoForge project and development environment
- [x] MVP-002: Independent simulation module — growth rules and unit tests run in the plain Java `:simulation` subproject, bundled into the mod JAR.
- [x] MVP-003: Persistent coffee batch data component — the `coffeebarista:coffee_batch` item component (species, source cherry grade, moisture, carried-forward quality) is saved and synced; green coffee carries it and planting beans never do.
- [x] MVP-004: Registries, serialization and automated tests

Agriculture
- [x] MVP-005: Arabica coffee species
- [x] MVP-006: Wild coffee generation — mature Arabica and Robusta patches generate in warm biomes and drop starter beans.
- [x] MVP-007: Perennial plant growth and harvesting
- [x] MVP-008: Environmental suitability and cherry quality

Processing
- [x] MVP-009: Drying rack block — four lots of up to 16 cherries; the loupe reports each one.
- [x] MVP-010: Moisture and drying simulation — racks react to biome, altitude, sun, rain and roofs while loaded.
- [x] MVP-011: Manual hulling recipe — dried cherries at 16% moisture or less are hulled in the crafting grid.
- [x] MVP-012: Green coffee batch generation — hulling gives two green coffee carrying species, source grade, moisture and quality.

Roasting and grinding
- [x] MVP-013: Roasting pan block — one charge of up to 16 green coffee, heated by the block below (magma, campfire, soul campfire, fire or lava); the loupe previews the roast.
- [x] MVP-014: Temperature and roast development simulation — the pan steps the roast every tick; the beans' colour, smoke and popping show each phase.
- [x] MVP-015: Light, medium, dark and defective outcomes — roasted coffee carries the roast and its quality in its coffee batch, and looks as dark as it was roasted.
- [x] MVP-016: Hand grinder and basic grind attributes — the hand grinder grinds up to 16 roasted coffee coarse, medium or fine; ground coffee carries the size and a consistency that depends on the setting and the roast.

Brewing and consumption
- [x] MVP-017: Basic pour-over brewer — ground coffee a dose at a time, water bottles or a bucket, and coffee cups filled from the carafe; cups carry dose, water and contact time, which depends on grind size and consistency.
- [ ] MVP-018: Extraction and flavor simulation
- [ ] MVP-019: Coffee cup item and consumption effects
- [ ] MVP-020: Coffee inspection tooltips — beans and cherries show genetics and fruit grade where available; brewed coffee tooltips are still pending.

Release readiness
- [ ] MVP-021: Crafting recipes and textures — pulping and loupe recipes and placeholder plant textures are in place.
- [ ] MVP-022: Advancement-based tutorial
- [ ] MVP-023: World save and reload testing — the plant block entity passes a serialization round trip; a full world reopen is still unverified.
- [ ] MVP-024: Dedicated server testing — all 8 tests passed on the headless GameTestServer; a standard dedicated server session is still unverified.
- [ ] MVP-025: Basic hopper automation and performance testing
