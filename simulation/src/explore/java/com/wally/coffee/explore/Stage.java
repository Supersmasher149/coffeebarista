package com.wally.coffee.explore;

/** The production stages the page is grouped by, in order. */
public enum Stage {
    GROWTH("Growth"),
    DRYING("Drying"),
    ROASTING("Roasting"),
    GRINDING("Grinding"),
    BREWING("Brewing and extraction"),
    DRINKING("Drinking");

    private final String title;

    Stage(String title) {
        this.title = title;
    }

    public String title() {
        return this.title;
    }
}
