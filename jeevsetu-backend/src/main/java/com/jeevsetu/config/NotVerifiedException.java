package com.jeevsetu.config;

// Thrown at login when the email is not verified yet. React then opens the "Enter code" page.
public class NotVerifiedException extends RuntimeException {

    private final String email;
    private final String devCode;       // only in demo mode (the code is shown on screen)

    public NotVerifiedException(String email, String message, String devCode) {
        super(message);
        this.email = email;
        this.devCode = devCode;
    }

    public String getEmail() {
        return email;
    }

    public String getDevCode() {
        return devCode;
    }
}
