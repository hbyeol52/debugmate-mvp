package com.debugmate.connection;

public enum ConnectionStatus {
    PENDING("요청 대기"), ACCEPTED("수락"), REJECTED("거절");
    private final String label;
    ConnectionStatus(String label) { this.label = label; }
    public String getLabel() { return label; }
}
