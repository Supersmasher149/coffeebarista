package com.wally.coffee.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

// The client classes cannot be started headless, so check at least that they load and initialise with Minecraft's client
// classes on the classpath
class ClientClassesTest {
    @Test
    void clientClassesLoad() throws ClassNotFoundException {
        Class.forName("com.wally.coffee.CoffeeBaristaClient", true, getClass().getClassLoader());
        Class.forName("com.wally.coffee.client.RoastLevelProperty", true, getClass().getClassLoader());
    }

    @Test
    void roastLevelPropertyIsNamedInTheMod() {
        assertEquals("coffeebarista:roast_level", RoastLevelProperty.ID.toString());
    }
}
