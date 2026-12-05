# Internal: builds the roast scene at the block it runs at. Use film/roast.
function coffeebarista:film/scene/clear
execute summon marker run function coffeebarista:film/scene/remember
fill ~-4 ~-1 ~2 ~4 ~-1 ~8 spruce_planks
fill ~-4 ~ ~8 ~4 ~4 ~8 white_terracotta
fill ~-2 ~ ~6 ~2 ~ ~6 bricks
setblock ~ ~ ~6 magma_block
setblock ~ ~1 ~6 coffeebarista:roasting_pan
tp @s ~0.5 ~ ~3.5 facing ~0.5 ~1.1 ~6.5
clear @s
give @s coffeebarista:green_coffee[coffeebarista:coffee_batch={species:"arabica",source_grade:"fine",moisture:11.0d,quality:72.0d}] 16
tellraw @s {"text":"Use the Green Coffee on the pan to load it. Take the beans off with an empty hand once they look right.","color":"green"}
