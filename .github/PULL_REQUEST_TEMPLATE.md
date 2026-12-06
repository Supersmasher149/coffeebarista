## What this changes

<!-- A sentence or two. Link the issue it closes, if any: "Closes #123". -->

## Checklist

- [ ] `./gradlew build` passes (this also runs the unit tests and the jar check)
- [ ] `./gradlew runGameTestServer` passes, if the change touches in-world behaviour
- [ ] New behaviour has a test (`:simulation` for rules, a gametest for in-world behaviour)
- [ ] Player-facing text follows the voice in `CLAUDE.md` ("Player-facing text") and every new key is in `en_us.json`
- [ ] Saved data stays loadable: new batch or plant fields are optional and have a fixture
- [ ] `README.md`, `CLAUDE.md` and the wiki are updated if the change affects them
- [ ] I am happy for this to be released under `LGPL-3.0-only`
