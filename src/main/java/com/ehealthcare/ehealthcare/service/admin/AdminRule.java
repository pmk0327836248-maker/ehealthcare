package com.ehealthcare.ehealthcare.service.admin;

public class AdminRule extends RuntimeException {
    public AdminRule(String message) { super(message); }

    static void require(boolean valid, String message) {
        if (!valid) throw new AdminRule(message);
    }
}
