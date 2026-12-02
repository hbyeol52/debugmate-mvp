package com.debugmate.connection;

public enum ConnectionType {
    COFFEE_CHAT("커피챗"), MENTORING("멘토링");
    private final String label;
    ConnectionType(String label) { this.label = label; }
    public String getLabel() { return label; }
}
