package com.fcc.bms.service;

import com.fcc.bms.exception.BankException;
import com.fcc.bms.model.User;

/** Holds the logged-in user. Cleared on logout. */
public final class Session {
    private Session() { }

    private static User current;

    public static void start(User user) { current = user; }
    public static void end() { current = null; }

    public static User user() {
        if (current == null) {
            throw new BankException("You are not logged in.");
        }
        return current;
    }
}
