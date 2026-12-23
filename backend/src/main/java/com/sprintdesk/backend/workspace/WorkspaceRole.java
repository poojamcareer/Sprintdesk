package com.sprintdesk.backend.workspace;

public enum WorkspaceRole {

    VIEWER(1),
    MEMBER(2),
    ADMIN(3),
    OWNER(4);

    private final int rank;

    WorkspaceRole(int rank) {
        this.rank = rank;
    }

    public boolean isAtLeast(WorkspaceRole other) {
        return this.rank >= other.rank;
    }
        public boolean outranks(WorkspaceRole other) {
        return this.rank > other.rank;
    }
}