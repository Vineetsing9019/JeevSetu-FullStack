package com.jeevsetu.models;

// Why the reporter closed the SOS
public enum CloseReason {
    ALREADY_HELPED("Someone already helped"),
    ANIMAL_GONE("The animal is not there now"),
    WRONG_REPORT("Reported by mistake"),
    OTHER("Other reason"),
    // set by the server only (CaseTimeoutJob), never chosen in the close form
    EXPIRED("No update for 7 days, closed automatically");

    private final String label;

    CloseReason(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
