package com.sixmonthslater.world;

public enum ZoneType {
    COUNTRY("Greenvale Country"),
    RESIDENTIAL("Suburbs"),
    COMMERCIAL("Downtown Commercial");

    public final String displayName;
    ZoneType(String displayName) { this.displayName = displayName; }
}
