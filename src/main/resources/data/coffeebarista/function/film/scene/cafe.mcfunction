# Internal: builds the cafe scene at the block it runs at. Use film/cafe.
# The chest holds one seed-to-cup pass: cherries for the rack, dried cherries to hull into Green Coffee, Green Coffee
# for the pan, Roasted Coffee for the grinder, four doses of Ground Coffee, a Paper for the brewer's filter, four Water Bottles
# and the four cups they fill.
function coffeebarista:film/scene/clear
execute summon marker run function coffeebarista:film/scene/remember
fill ~-5 ~-1 ~2 ~5 ~-1 ~8 spruce_planks
fill ~-5 ~ ~8 ~5 ~3 ~8 white_terracotta
fill ~-4 ~ ~6 ~4 ~ ~6 polished_andesite
setblock ~-1 ~ ~6 magma_block
setblock ~-3 ~1 ~6 coffeebarista:drying_rack
setblock ~-1 ~1 ~6 coffeebarista:roasting_pan
setblock ~1 ~1 ~6 coffeebarista:hand_grinder[facing=north]
setblock ~3 ~1 ~6 coffeebarista:pour_over_brewer
setblock ~5 ~ ~6 chest[facing=north]{Items:[{Slot:0b,id:"coffeebarista:arabica_cherries",count:16,components:{"coffeebarista:fruit_quality":"fine","coffeebarista:genetics":{species:"arabica",vigor:5,yield:5,quality:7,drought_tolerance:4,temperature_tolerance:4,disease_resistance:4,generation:0}}},{Slot:1b,id:"coffeebarista:dried_cherries",count:8,components:{"coffeebarista:coffee_batch":{species:"arabica",source_grade:"fine",moisture:11.0d,quality:72.0d},"coffeebarista:drying_history":{lowest_moisture:11.0d,spoilage:0.4d,start_quality:70.0d}}},{Slot:2b,id:"coffeebarista:green_coffee",count:16,components:{"coffeebarista:coffee_batch":{species:"arabica",source_grade:"fine",moisture:11.0d,quality:72.0d}}},{Slot:3b,id:"coffeebarista:roasted_coffee",count:16,components:{"coffeebarista:coffee_batch":{species:"arabica",source_grade:"fine",moisture:1.5d,quality:72.0d,roast:{outcome:"medium",development:1.42d}}}},{Slot:4b,id:"coffeebarista:ground_coffee",count:4,components:{"coffeebarista:coffee_batch":{species:"arabica",source_grade:"fine",moisture:1.5d,quality:72.0d,roast:{outcome:"medium",development:1.42d},grind:{size:"medium",consistency:76.0d}}}},{Slot:5b,id:"minecraft:potion",count:1,components:{"minecraft:potion_contents":{potion:"minecraft:water"}}},{Slot:6b,id:"minecraft:potion",count:1,components:{"minecraft:potion_contents":{potion:"minecraft:water"}}},{Slot:7b,id:"minecraft:potion",count:1,components:{"minecraft:potion_contents":{potion:"minecraft:water"}}},{Slot:8b,id:"minecraft:potion",count:1,components:{"minecraft:potion_contents":{potion:"minecraft:water"}}},{Slot:9b,id:"coffeebarista:coffee_cup",count:4},{Slot:10b,id:"minecraft:paper",count:1}]}
tp @s ~0.5 ~ ~0.5 facing ~0.5 ~1.2 ~6.5
clear @s
tellraw @s {"text":"Everything for one cup is in the chest. Hull the dried cherries in your crafting grid.","color":"green"}
