package com.wally.coffee.gametest;

import com.wally.coffee.CoffeeBarista;

import net.neoforged.bus.api.IEventBus;
import com.wally.coffee.gametest.dev.DevCommand;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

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
        GuideGameTests.addTests();
        AutomationGameTests.addTests();
        FilmGameTests.addTests();
        DevCommandGameTests.addTests();
        GameTestSupport.register(modEventBus);
        // /coffeebarista dev ..., for playtesting: here, so only dev runs have it
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> DevCommand.register(event.getDispatcher()));
    }
}
