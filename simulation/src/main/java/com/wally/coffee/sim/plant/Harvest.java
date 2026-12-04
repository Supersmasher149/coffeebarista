package com.wally.coffee.sim.plant;

// What one picking yields. Every cherry in it carries the same genetics and grade.
public record Harvest(int cherries, Genetics offspring, FruitGrade grade) {}
