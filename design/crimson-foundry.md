# Crimson Foundry: visual design guide

*CoffeeBarista · Design draft v0.1*

**Scope.** The mod is and stays **CoffeeBarista** (display name) with the id `coffeebarista`. **Crimson Foundry** is the fictional in-world company that builds the mod's machines. Its name, nameplate and mechanical-bean badge appear on later-tier equipment (drum roaster, espresso machine, automated lines), never as the mod's own name. Tier 1 (drying rack, roasting pan, hand grinder, carafe brewer) stays rustic and hand-made: wood, glass, ceramic and burlap, with brass as the only Foundry accent. The crimson enamel and cast iron mark the step up to machines. The palette ramps, materials and accessibility rules below apply to every new texture; the machine styling and interface sections apply from the machine tiers on.

**Selected direction.** Crimson Foundry uses the six-color Crimson Foundry palette and an industrial dark interface. The selected palette and the design values in this guide are proposals pending in-game testing. Contrast ratios below are calculations for flat colors. Minecraft lighting, texture readability, GUI scaling, and player usability remain untested.

# Brand vision

CoffeeBarista follows specialty coffee from cultivated seed to carefully brewed cup, and Crimson Foundry is the maker whose machines take it from the farm to the factory. A player might grow a hillside crop, tune a small-batch roast, or connect processing equipment into an automated line. The same materials and details should make those settings feel like parts of one world.

| Pillar | What players should see |
| - | - |
| Agriculture | Botanical silhouettes, visible changes in cherry ripeness, wood and burlap, and labels that identify cultivar or lot. |
| Artisan coffee | Purpose-built brewers, ceramic cups, roast records, and the tactile details of a small specialty roastery. |
| Automation | Painted cast iron, readable gauges, visible pipe connections, and distinct input and output faces. |

The mood is warm and mechanical, drawing on vintage roasteries, agricultural equipment, and classic espresso machines. Use precise, familiar coffee terms in player-facing copy. **Grow. Roast. Engineer.** is an optional tagline for CoffeeBarista's later, machine-tier promotion.

# Color system

## Primary palette

| Color | Hex | Role |
| - | - | - |
| **Oxblood** | `#801C25` | Recessed red paint, pressed control fills, and deep packaging fields. |
| **Crimson** | `#B52A36` | Signature enamel on machine faces, wordmark accents, and primary control fills. |
| **Charcoal** | `#292B2D` | Cast-iron bodies, GUI panel grounds, and dark ink on cream labels. |
| **Steel gray** | `#626664` | Neutral fittings, worn steel, and decorative dividers. |
| **Aged brass** | `#CFAC70` | Handles, fasteners, nameplates, gauge details, and focus rings on dark surfaces. |
| **Warm cream** | `#EEE5D5` | Main interface text, dial faces, and paper labels. |

Give charcoal the largest surface in machine GUIs. Use red where it identifies the brand or leads to the main action. Keep brass to small functional details. Use local greens, wood browns, and copper tones for plants and materials. Those colors support the six brand anchors.

## Pixel-art tonal ramps

Read each row from deepest shade to brightest highlight. The middle column of shades contains the usual base. Oxblood and steel gray also anchor adjacent shades where shown.

| Material | Deep | Shadow | Base | Light | Glint |
| - | - | - | - | - | - |
| Red enamel | `#4C141B` | `#801C25` | `#B52A36` | `#D96368` | `#EB9791` |
| Dark metal | `#1C1E20` | `#222426` | `#292B2D` | `#444846` | `#626664` |
| Exposed steel | `#353836` | `#4B504E` | `#626664` | `#888E89` | `#ADB3AD` |
| Brass | `#533B23` | `#937143` | `#CFAC70` | `#E3C58A` | `#F3DDB0` |
| Paper and ceramic | `#8E7C65` | `#C9B99E` | `#EEE5D5` | `#F6EFE3` | `#FFF9EF` |

Start with shadow, base, and light on a 16×16 sprite. Use the deepest shade for recesses and save glints for a fastener, lip, or exposed edge. The ramps describe material shading. Use the separate interface pairings below for text and controls.

# Accessibility

Use 4.5:1 for ordinary text and 3:1 for meaningful control boundaries, focus indicators, and chart marks against adjacent colors. These are project targets drawn from web accessibility criteria. [W3C WCAG 2.2](https://www.w3.org/TR/WCAG22/#contrast-minimum)

| Flat color pairing | Ratio | Application |
| - | -: | - |
| Cream on charcoal | 11.37:1 | Body text, units, slot labels, and tooltips. |
| Brass on charcoal | 6.62:1 | Secondary readouts and keyboard focus rings. |
| Cream on crimson | 5.02:1 | Primary button label. |
| Cream on oxblood | 7.96:1 | Pressed button label and packaging text. |
| Crimson or steel gray on charcoal | 2.27:1 / 2.44:1 | Decorative accents. Give a crimson button a cream or brass outline where its edge must be visible. |

Pair every state color with a plain-language label and an icon or shape. Use line style and direct labels to distinguish chart series. Keep essential numbers and units readable when a chart is collapsed. Use visible keyboard focus, keep controls in reading order, and place explanations in visible text or a focusable tooltip. Check the rendered interface at the smallest supported GUI scale, in grayscale and color-vision simulations, and with longer localized labels.

# Typography

| Role | Typeface | Use |
| - | - | - |
| Display | Barlow Condensed Bold | Wordmark studies, major headings, and machine title plates in artwork. |
| Editorial | Roboto Slab | Field journals, origin stories, and coffee labels. |
| Body | Inter | Documentation, promotional copy, and captions. |
| Technical | IBM Plex Mono | Batch codes, specification labels, and fixed-width readings in artwork. |
| In game | Minecraft’s standard font | Live labels, controls, tooltips, and localized readouts. |

Use sentence case for controls and reserve capitals for short labels or the wordmark. Keep live text separate from textures so it can be translated and scale with the interface. Use consistent units and formats, such as `204.6 °C`, `8.2 °C/min`, and `08:42`.

# Logo and iconography

These are Crimson Foundry's marks, for machine nameplates and badges in the world. The mod's own listing icon and name stay CoffeeBarista's.

**Primary mark.** Start with a mechanical coffee bean. Use a single bean silhouette and make its center seam the defining cut. A few broad gear-like cuts or a simple machine-plate surround can carry the engineering reference. Pair the mark with the Crimson Foundry wordmark on machine nameplates and in-world signage.

**Companion marks.** Use a botanical coffee sprig seal for farm sacks and origin labels. Use a simplified roaster badge for machine nameplates. Give each mark a one-color version and preserve the bean silhouette in the smallest primary variant.

Prototype a hand-tuned 16×16 mark for small sprites and inspect it at native size. Keep the seam and outer contour visible on charcoal and cream. For gameplay icons, use distinct silhouettes for seed, cherry, bean, heat, and fluid. Pair ambiguous or critical icons with text.

# Materials and textures

| Material | Where it belongs | Pixel treatment |
| - | - | - |
| Wood and burlap | Drying racks, crates, green coffee sacks | Broad grain, short seams, and a clear folded or tied edge. |
| Cast iron and enamel | Frames, drums, machine housings | Dark masses, crimson faces, crisp seams, sparse rivets. |
| Steel | Shafts, trays, burrs, hinges | Cooler edges and short directional highlights. |
| Copper and brass | Heat and fluid lines, precision fittings, controls | Copper for pipes and coils. Brass for knobs, collars, and gauges. |
| Glass and ceramic | Sight windows, brewers, cups | Thin reflections on glass. Chunky rim and broader glaze highlight on ceramic. |

Start with 16×16 textures for standard blocks and inventory sprites. Consider 32×32 for detailed machine faces that need more room to show function, and compare them in-world beside 16×16 neighbors. Use clustered pixel shapes, a consistent upper-edge light cue, and restrained wear at contact points. Preserve recognizable silhouettes in the hotbar and distinguish growth stages with leaf or fruit shapes as well as color. Keep gradients and surface noise coarse enough to read at native scale.

# Machine styling

Machine fronts should reveal their purpose before the player opens the GUI. Show a feed point, a working chamber or tool, and an outlet where the machine has one. Use their shape and placement to distinguish them, and keep port symbols consistent on models and in the GUI.

| Equipment | Distinguishing features |
| - | - |
| Drying rack | Wood frame, exposed mesh or slats, visible coffee layer. |
| Drum roaster | Crimson enamel hood, charcoal drum, brass gauge, and a recognizable discharge chute. |
| Burr grinder | Top hopper, enclosed burr housing, and a low grounds outlet. |
| Espresso machine | Enamel side panels, steel drip tray, group head, and steam wand silhouette. |
| Automated equipment | Reinforced frames, repeated fittings, and visible connections for materials or fluids. |

Use the same housing, handles, and fastener vocabulary across equipment. Add a visible movement cue or distinct indicator shape when equipment runs, while keeping the input and output faces recognizable across states.

# Industrial dark interface

Use **charcoal panels** with `#1C1E20` instrument wells, warm cream text, steel-gray decorative rules, and aged-brass trim or focus. Fill the primary action with crimson and use oxblood for its pressed state. Preserve the outline and text through hover, press, and focus. Give disabled actions an inactive treatment and a readable reason where one is useful.

## Precision Drum Roaster example

| Screen region | Content and treatment |
| - | - |
| Header | **Precision Drum Roaster**, batch **0042**, and the current roast phase. |
| Readouts | **Bean temperature** 204.6 °C, **Rate of rise** 8.2 °C/min, and **Elapsed** 08:42. |
| Plot | Temperature in brass with a solid line. Rate of rise in `#D96368` with a dashed line. Label both and show time and units. |
| Controls | **Drop batch** as the primary action and **Save profile** as secondary. Show why an unavailable action is disabled. |
| Slots | **Input** and **Output** use the same symbols as the corresponding ports. Keep labels visible at small scales. |

Use labeled status markers. For example, **Idle** uses a circle, **Roasting** a filled triangle, and **Fault** a warning triangle with an exclamation and a reason. Give the fault its own brighter red, `#FF8C8C`, and keep the status marker distinct from crimson action buttons. Apply the layout pattern to the plant inspector, grinder, and other machine screens as their controls require.

# Coffee packaging and promotion

**Green coffee.** Use a burlap sack with an oxblood stamp and botanical seal. Let the sack shape and tied top read in the inventory. Show cultivar and origin in the tooltip or full label.

**Roasted coffee.** Use a folded bag with a cream paper face, charcoal type, and an oxblood or crimson field. Order the full label by **roaster (the player's own brand, see the player expression pillar) → origin or lot name → process and roast → batch number**. A concept label might read **Hillside Roasters / Mountain Arabica / Washed · Medium Roast / Lot 0042**. Use a printed roast name alongside any colored roast band. Keep tiny artwork to a mark, label block, and seam. Put detail in readable text.

**Mod listings and promotional art.** The listings are CoffeeBarista's: its name and icon lead. Once machine tiers ship, the Foundry's red enamel and badge can appear in the banner and screenshots as the machines' look. Show a farm, an artisan station, and an automated line across the image set so viewers see the range of the simulation. Feature labels should reflect the build shown.

# Naming conventions

Decided 2026-12-06: the mod keeps its name and ids. Crimson Foundry is a brand inside the game, not the mod's name.

| Surface | Convention |
| - | - |
| Display name | **CoffeeBarista** in game, in documentation and on listings. |
| Mod ID and asset namespace | `coffeebarista`, unchanged. |
| Java package | `com.wally.coffee`, with the rules in `:simulation` (`com.wally.coffee.sim`), unchanged. |
| Release filename | `coffeebarista-<version>.jar`. |
| Crimson Foundry | In-world only: machine nameplates, badges, and machine names where a maker fits (e.g. "Crimson Foundry Drum Roaster" in a tooltip or nameplate texture), always translatable through `en_us.json`. |

Use descriptive title case for item and machine display names and lowercase snake case for resource paths, as the mod already does (`coffeebarista:drying_rack`, `coffeebarista:roasting_pan`). New machines follow the same pattern, e.g. `coffeebarista:drum_roaster` and `coffeebarista:espresso_machine`. Never rename a registered id: saves and hoppers depend on them.

# Asset acceptance checklist

Mark applicable items complete during review and attach screenshots or source references with the asset.

- [ ] **Identity.** Display text and asset names follow the naming conventions above (CoffeeBarista for the mod, Crimson Foundry only on machines). Red, brass, and neutrals follow their assigned roles.

- [ ] **Pixel art.** A sprite reads at native size. The model reads in inventory and in-world beside vanilla blocks. Check front and side views under daylight and low light.

- [ ] **Materials and states.** Texture scale, seams, and highlights agree across related assets. Growth, activity, input, and output are recognizable by shape or labeling as well as color. For generated textures, check a greyscale contact sheet (`python3 tools/textures/sheet.py --grey OUT.png 8 6 <pngs>`): every state must still be told apart.

- [ ] **Interface contrast.** Verify rendered text and control contrast, including focus and hover. Check the smallest supported GUI scale, long translations, and a color-vision simulation.

- [ ] **Interaction.** Check keyboard order and visible focus. Verify enabled, pressed, and disabled action states and confirm fault messages name the problem.

- [ ] **Small marks and packaging.** Inspect the smallest logo variant on dark and light grounds. Check that the bag or sack reads at item size and that full label details appear as readable text.

- [ ] **Handoff.** Include editable sources, final exports, and asset paths. Record the tested build, scale, lighting, and any changes to the proposed values.

For the first review, check a ripe coffee cherry sprite, a green coffee sack, and a Drum Roaster block with its GUI. Together they exercise the palette across crops, packaging, machinery, and controls.
