package com.wally.coffee.gametest;

import com.wally.coffee.CoffeeBarista;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

// The gametest source set's own entry point, a second @Mod of the same mod id that only dev and gametest runs load:
// the released jar has no gametest classes.
@Mod(CoffeeBarista.MODID)
public final class CoffeeBaristaGameTests {
    public CoffeeBaristaGameTests(IEventBus modEventBus) {
        PlantGameTests.addTests();
        SaveGameTests.addTests();
        DryingGameTests.addTests();
        RoastGameTests.addTests();
        GrindGameTests.addTests();
        BrewGameTests.addTests();
        DrinkGameTests.addTests();
        AdvancementGameTests.addTests();
        RecipeGameTests.addTests();
        AutomationGameTests.addTests();
        FilmGameTests.addTests();
        GameTestSupport.register(modEventBus);
    }
}
