package com.wally.coffee.explore;

/**
 * One chart of the balance explorer. A chart runs the real simulation rules through their public API and returns its
 * HTML (inline SVG, tables). To add one, write a class implementing this and list it in {@link Charts}.
 */
public interface Chart {
    /** The stage whose section it appears in. */
    Stage stage();

    /** A short unique name, used as the HTML anchor. */
    String id();

    String title();

    /** One line saying what to look for. */
    String caption();

    /** The chart itself as an HTML fragment. */
    String render();
}
