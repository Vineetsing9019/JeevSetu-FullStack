package com.jeevsetu.models;

// What is wrong with the animal. "label" is the word shown on screen.
public enum Problem {
    BLEEDING("Bleeding"),
    ACCIDENT("Hit by vehicle"),
    UNCONSCIOUS("Not moving"),
    CANT_WALK("Can't walk"),
    TRAPPED("Stuck / trapped"),
    SICK("Sick / vomiting"),
    SKIN("Ticks / skin"),
    WEAK("Weak / hungry");

    private final String label;

    Problem(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
