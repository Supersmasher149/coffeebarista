# Accessibility

CoffeeBarista aims to be playable by as many people as possible. This page describes what the mod does today, where it falls short, and how to help improve it.

## Design goal

One of the mod's design pillars is that players can make ordinary coffee without understanding the maths behind it. The simulation has depth, but you never need to read a number to get a good cup. The numbers are there for players who want to chase exceptional coffee.

## What helps today

### Learning the mod

- **A step-by-step tutorial.** The advancement tab walks through every stage: wild beans, planting, harvest, drying, hulling, roasting, grinding, brewing and drinking. Each description says how to do that step.
- **Recipe book support.** Every recipe unlocks when you first hold the item you need for it, and appears in the vanilla recipe book.
- **Messages that say what to do next.** When an action can't happen, the message names the fix, for example "Nothing in the pan. Use Green Coffee on it."
- **Plain language.** Text uses short, plain words and consistent units (15 g, 250 ml, 3 min). Times show as minutes and seconds, and scores show as `67/100`.

### Reading information

- **Everything is also text.** Tooltips and the Coffee Loupe describe an item or block in words, so you don't have to judge quality by eye.
- **Short tooltips by default.** Each item shows what matters at that stage, such as moisture, roast, grind or taste. Hold Shift for the full numbers, or turn on **Always Show Full Tooltips** in the mod's config screen (Display section) to see them without holding a key.
- **Roast progress uses more than colour.** The roasting pan shows its phase through bean colour, particles and sounds.

### Controls and effort

- **Held right-click repeats** where an action repeats, such as turning the hand grinder's crank, so you don't need to click many times.
- **Automation.** Every station works with hoppers and other item handlers, so repetitive hand work can be handed off to machines.
- **No fast reflexes needed.** There are no timing minigames. Stations step on their own clock, and unloaded stations pause rather than spoil.
- **Configurable rules.** Gameplay options are in the mod's config screen, with a description for each. Display options, such as always showing full tooltips, are personal and apply only to you.

## Known gaps

- **Colour.** Plant condition, roast level and drying state are partly shown through texture colour. There is no colour-blind palette or high-contrast texture option yet. The Coffee Loupe's text readout is the best workaround.
- **Language.** Only English (`en_us`) is provided.
- **Screen readers.** The mod adds no narration of its own. It relies on what vanilla Minecraft provides.
- **Sound.** Roasting sounds are a cue, not the only one, but there are no dedicated captions or sound options beyond vanilla's.
- **Visual effects.** Particles are used on the roasting pan. They can be reduced with Minecraft's own particle setting.

## Tips for players

- Use the **Coffee Loupe** to get a written readout of a plant, rack, pan or brewer.
- Turn on Minecraft's **Narrator**, **subtitles** or **particles** settings as suits you.
- A **resource pack** can change the mod's textures. If you make a high-contrast or colour-blind-friendly pack, we'd love to link to it.

## Help us improve

Accessibility problems count as bugs here. Please [open an issue](https://github.com/Supersmasher149/coffeebarista/issues) if:

- something can't be read, seen, heard or operated;
- a message doesn't tell you what to do next;
- a texture is hard to tell apart from another.

Say what you were trying to do and what got in the way. You don't need to suggest a fix. Pull requests that improve accessibility are welcome, including translations, textures, text changes and config options; see [CONTRIBUTING.md](CONTRIBUTING.md).
