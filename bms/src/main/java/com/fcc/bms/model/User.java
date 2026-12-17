package com.fcc.bms.model;

/** A login record. customerId is null for administrators. */
public record User(int id, String username, String passwordHash, String salt, Role role, Integer customerId) { }
