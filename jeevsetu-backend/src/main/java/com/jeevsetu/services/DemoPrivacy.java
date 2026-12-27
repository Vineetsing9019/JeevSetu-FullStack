package com.jeevsetu.services;

import com.jeevsetu.dto.Dtos.AdminUserDto;
import com.jeevsetu.dto.Dtos.UserDto;

// On the public online demo anybody can press "Try as Admin". So the admin screens there must not show
// the private details of real people who made an account: phone, email and address are partly hidden.
// The sample accounts (Amit, Priya ...) are made up, so they are shown in full.
public class DemoPrivacy {

    public static final String HIDDEN = "Hidden on the demo";

    // "9812345210" -> "98•••••210" (first 2 and last 3 digits)
    public static String phone(String phone) {
        if (phone == null) return null;
        if (phone.length() < 6) return "•••";
        return phone.substring(0, 2) + "•••••" + phone.substring(phone.length() - 3);
    }

    // "rahul.sharma@gmail.com" -> "r•••@gmail.com"
    public static String email(String email) {
        if (email == null) return null;
        int at = email.indexOf('@');
        if (at < 1) return "•••";
        return email.charAt(0) + "•••" + email.substring(at);
    }

    // "Rahul Sharma" -> "Rahul S."
    public static String name(String name) {
        if (name == null) return null;
        String[] parts = name.trim().split(" ");
        if (parts.length < 2) return parts[0];
        return parts[0] + " " + parts[parts.length - 1].charAt(0) + ".";
    }

    private static String hidden(String value) {
        return value == null ? null : HIDDEN;
    }

    // the city stays (it is not private); the exact place and the address are hidden
    public static AdminUserDto mask(AdminUserDto u) {
        return new AdminUserDto(u.id(), name(u.name()), email(u.email()), phone(u.phone()), u.city(), hidden(u.address()),
                u.role(), null, null, hidden(u.locationName()), u.active(), u.createdAt(), u.reports(), u.helped(), u.verified());
    }

    public static UserDto mask(UserDto u) {
        return new UserDto(u.id(), name(u.name()), email(u.email()), phone(u.phone()), u.city(), hidden(u.address()),
                u.role(), null, null, hidden(u.locationName()), u.active(), u.createdAt());
    }
}
