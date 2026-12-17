package com.fcc.bms.service;

import com.fcc.bms.dao.UserDao;
import com.fcc.bms.exception.BankException;
import com.fcc.bms.model.Role;
import com.fcc.bms.model.User;
import com.fcc.bms.util.PasswordHasher;
import com.fcc.bms.util.Validator;

public class AuthService {
    private static final String BAD_LOGIN = "Invalid username or PIN/password.";
    private final UserDao userDao = new UserDao();

    /** Verifies credentials for the expected role. The same message is used for every failure. */
    public User login(String username, String secret, Role expectedRole) {
        if (username == null || username.isBlank() || secret == null || secret.isEmpty()) {
            throw new BankException("Please enter both your username and your "
                    + (expectedRole == Role.CUSTOMER ? "PIN." : "password."));
        }
        return Tx.run(c -> {
            User user = userDao.findByUsername(c, username.trim()).orElse(null);
            if (user == null || user.role() != expectedRole
                    || !PasswordHasher.verify(secret, user.salt(), user.passwordHash())) {
                throw new BankException(BAD_LOGIN);
            }
            return user;
        });
    }

    public void changeSecret(User user, String oldSecret, String newSecret, String confirm) {
        String what = user.role() == Role.CUSTOMER ? "PIN" : "password";
        if (oldSecret == null || oldSecret.isEmpty()) {
            throw new BankException("Please enter your current " + what + ".");
        }
        Validator.secret(user.role(), newSecret);
        if (!newSecret.equals(confirm)) {
            throw new BankException("The new " + what + " and its confirmation do not match.");
        }
        if (newSecret.equals(oldSecret)) {
            throw new BankException("The new " + what + " must be different from the current one.");
        }
        Tx.run(c -> {
            User fresh = userDao.findById(c, user.id()).orElseThrow(() -> new BankException("User not found."));
            if (!PasswordHasher.verify(oldSecret, fresh.salt(), fresh.passwordHash())) {
                throw new BankException("The current " + what + " is incorrect.");
            }
            String salt = PasswordHasher.newSalt();
            userDao.updateSecret(c, fresh.id(), PasswordHasher.hash(newSecret, salt), salt);
            return null;
        });
    }
}
