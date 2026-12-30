package com.sprintdesk.backend.realtime;

import java.security.Principal;

/** The identity of a connected WebSocket user. Its name is the user id, which is what events are addressed to. */
public record StompUser(String name) implements Principal {

    @Override
    public String getName() {
        return name;
    }
}