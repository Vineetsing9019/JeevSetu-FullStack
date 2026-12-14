package com.jeevsetu.models;

// The life of an SOS: OPEN -> GOING -> AT_VET -> SAFE. CLOSED = the reporter closed an OPEN SOS.
public enum CaseStatus {
    OPEN, GOING, AT_VET, SAFE, CLOSED
}
