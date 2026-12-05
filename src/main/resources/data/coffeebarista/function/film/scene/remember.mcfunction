# Internal: run as a marker summoned where a scene is built, stores that block for the next scene or film/reset to clear.
execute store result storage coffeebarista:film last.x int 1 run data get entity @s Pos[0]
execute store result storage coffeebarista:film last.y int 1 run data get entity @s Pos[1]
execute store result storage coffeebarista:film last.z int 1 run data get entity @s Pos[2]
kill @s
