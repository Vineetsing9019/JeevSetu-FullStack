package com.jeevsetu.models;

// The animal in the SOS. "label" is the word shown on screen.
public enum Animal {
    DOG("Dog"), CAT("Cat"), COW("Cow"), GOAT("Goat"), BIRD("Bird"), MONKEY("Monkey"), HORSE("Horse"), OTHER("Other");

    private final String label;

    Animal(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
