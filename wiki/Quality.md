# Quality

## Check your coffee

Hover over coffee in your inventory to see its grade and the details that matter for that step. Hold Shift over a processed batch to see the score and its history through the stations. Use a Coffee Loupe (`coffeebarista:coffee_loupe`) on a shrub or station for a live report in chat.

Start your next batch with ripe cherries, take them off the rack as soon as they're ready, and try a medium roast, Medium grind and equal numbers of doses and pours. Compare the score before and after a step to see what changed.

## Mastery

### Where the score starts

Fresh cherries carry a grade from their growing conditions and a set of offspring genetics for replanting. Once the rack starts a batch, the grade sets its starting score. The batch stores species and original cherry grade alongside its changing moisture and quality score. The seeds for planting carry forward the genetics instead.

| Grade | Score range | Starting batch score |
| --- | --- | ---: |
| Defective | Below 25 | 15 |
| Standard | 25 to below 60 | 45 |
| Fine | 60 to below 80 | 70 |
| Specialty | 80 to 100 | 90 |

The current batch grade comes from the score, which is bounded from 0 to 100. The original cherry grade stays on the batch even if processing changes the current grade.

### How processing changes it

| Step | What happens to the batch |
| --- | --- |
| [Drying](Drying-and-Hulling) | Updates moisture and subtracts drying defects and spoilage from the starting score. |
| [Hulling](Drying-and-Hulling) | Passes on the batch and score. |
| [Roasting](Roasting) | Uses the incoming score, then adjusts it for roast level, species, starting moisture and heat history. Defects cap it. |
| [Grinding](Grinding) | Adds size and consistency. The score stays the same. |
| [Brewing](Brewing) | Adds the brew and extraction, then deducts for yield or strength outside the target, consistency below 80%, or a defective roast. |
| [Drinking](Drinking) | Uses the cup's quality and flavour to choose the effects. |

### Read the item tooltip

Planting beans and fresh cherries with genetics show their variety, generation and traits. Graded cherries also show their harvest grade. A processed item shows its species and current grade. Before roasting you can see moisture. Roasted coffee and grounds show the roast, including defects, and grounds show grind size and evenness. A cup with extraction shows its taste.

With Shift held, or with **Always Show Full Tooltips** turned on in the mod's config screen, the processed tooltip adds origin, current score out of 100, and moisture on unbrewed batches. On a brewed cup it also shows the roast, grind, dose, water, ratio, contact time, a flavour note, and yield and strength against their ideal ranges. Dried cherries include a hulling hint in both views.

### Inspect a block with the loupe

| Block | What the loupe reads |
| --- | --- |
| Coffee plant | Genetics, stage, health, stress, water, nutrients, soil, climate, light, fit and developing fruit grade when available. |
| Drying rack | Sun and rain exposure, and each lot's count, species, moisture, status, grade, mould and time estimate when available. |
| Roasting pan | Heat tier, bean count, phase, temperature, time, moisture and the result if taken off now. |
| Hand grinder | Setting, load, roast, turns and predicted grind consistency. |
| Carafe brewer | Dose, grind, roast and once wet, water, ratio, drawdown, yield, strength, flavour and progress or servings left. |
