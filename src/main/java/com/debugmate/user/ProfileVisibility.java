package com.debugmate.user;

public enum ProfileVisibility {
    PUBLIC("전체 공개"),
    MEMBERS("회원 공개"),
    PRIVATE("비공개");

    private final String label;

    ProfileVisibility(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
