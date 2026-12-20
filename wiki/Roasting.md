# Roasting

## Roast over a campfire

Put a Roasting Pan (`coffeebarista:roasting_pan`) directly above a lit regular campfire and use Green Coffee (`coffeebarista:green_coffee`) on the empty pan. It holds one charge of up to 16. Until the beans start browning, using more of the same Green Coffee tops the charge up to 16. For a medium roast, wait through first crack until the beans reach the developing phase, then use an empty hand to take the Roasted Coffee (`coffeebarista:roasted_coffee`) off before second crack.

Use a Coffee Loupe (`coffeebarista:coffee_loupe`) on the pan at any point. It reports the heat, phase, time, temperature and moisture, and previews the roast and grade you'd get if you took the beans off now.

## Mastery

### Pick a heat source

Only the block directly below the pan supplies heat. A tagged block with a lit state must be lit. If a block belongs to multiple heat tiers, the hottest wins.

| Tier | Block tag | Default heat sources |
| --- | --- | --- |
| Low | `coffeebarista:roasting_heat/low` | Magma Block |
| Medium | `coffeebarista:roasting_heat/medium` | Campfire |
| High | `coffeebarista:roasting_heat/high` | Soul Campfire |
| Searing | `coffeebarista:roasting_heat/searing` | Fire, Soul Fire, Lava |

A regular campfire usually reaches first crack in about a minute with properly dried beans. Low heat can prolong browning. High heat shortens the window before the next roast level. Searing heat quickly scorches the beans.

### Read the beans

| Phase | What you see and hear |
| --- | --- |
| Drying out | Pale beans and white wisps as water escapes. |
| Browning | Beans turn tan from 150°C, with more white wisps. |
| First crack | Popping sound at 196°C. Beans can still be underdeveloped early in this phase. |
| Developing | Darker brown beans and light smoke after first crack. This is the medium roast window when there's no defect. |
| Second crack | A higher, quieter crack and darker beans. This is the dark roast window when there's no defect. |
| Smoking | Heavy smoke and an extinguishing sound on transition. The roast is burnt. |

![Beans in the developing phase](../src/main/resources/assets/coffeebarista/textures/block/roasting_pan_beans_developing.png)

### Stop at the roast you want

| Roast | Development |
| --- | --- |
| Light | 0.30 to below 1.00, after the start of first crack |
| Medium | 1.00 to below 2.75, in the developing phase |
| Dark | 2.75 to below 4.25, in second crack |
| Defective | A roasting defect takes precedence over the roast level |

Taking the beans off before browning returns Green Coffee, possibly slightly drier. Once browned, they come off as Roasted Coffee. Take them off to end the roast. If you remove the heat and leave them in the pan, residual heat can still develop the beans as they cool.

### Roasting defects and quality

Taking browned beans off below 0.30 development gives an underdeveloped roast. Browning for 80 seconds before first crack bakes the batch. Searing heat can scorch it, and development of 4.25 or more burns it. A defective roast has a score of 15 or below. A rush to first crack in under 40 seconds or browning for more than 50 seconds can cost quality even if the roast escapes a defect.

Green coffee at 9–12% moisture roasts most evenly. Robusta heats a little more slowly. Light roasting amplifies differences in incoming quality and costs Robusta extra points. Dark roasting brings scores closer to 50 before other adjustments and gives Robusta a small bonus.
