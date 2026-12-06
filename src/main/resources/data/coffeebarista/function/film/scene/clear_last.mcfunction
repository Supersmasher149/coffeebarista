# Internal: clears the last scene built, wherever it was, and forgets it. Scenes remember their spot in storage.
execute if data storage coffeebarista:film last run function coffeebarista:film/scene/clear_at with storage coffeebarista:film last
execute if data storage coffeebarista:film last run data remove storage coffeebarista:film last
