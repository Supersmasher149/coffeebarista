# One-time prep for a creative superflat filming world: endless clear noon, no mobs, creative mode.
# Run once: /function coffeebarista:film/setup
time set noon
weather clear
gamerule doDaylightCycle false
gamerule doWeatherCycle false
gamerule doMobSpawning false
gamemode creative @s
tellraw @s {"text":"CoffeeBarista filming set ready: noon, clear sky, no mobs.","color":"green","bold":true}
tellraw @s {"text":"Stand on flat ground and run a scene. It builds in front of you (south), clears its area first and swaps your inventory for what the shot needs."}
tellraw @s ["",{"text":"film/roast","color":"gold"},{"text":": roasting pan on magma, 16 Green Coffee."}]
tellraw @s ["",{"text":"film/rain","color":"gold"},{"text":": a roofed and an open drying rack in the rain, 128 cherries."}]
tellraw @s ["",{"text":"film/loupe","color":"gold"},{"text":": a ripe Arabica shrub by water, a Coffee Loupe and a balanced Brewed Coffee."}]
tellraw @s ["",{"text":"film/robusta","color":"gold"},{"text":": one lone Robusta and a pair, Bone Meal and a Coffee Loupe."}]
tellraw @s ["",{"text":"film/cafe","color":"gold"},{"text":": the four stations in a row, a chest with one seed-to-cup pass."}]
tellraw @s ["",{"text":"film/reset","color":"gold"},{"text":": clear sky and removes the last scene."}]
tellraw @s {"text":"Speed time up with /tick rate 200 and set it back with /tick rate 20 (functions can't change the tick rate).","color":"gray"}
