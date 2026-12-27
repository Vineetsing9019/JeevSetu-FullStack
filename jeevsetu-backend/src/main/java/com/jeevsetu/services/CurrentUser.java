package com.jeevsetu.services;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.jeevsetu.models.User;

// Gives the logged-in user of this request. JwtTokenFilter already read the user from the database
// and kept it in Spring Security's context, so there is no second database lookup here.
@Component
public class CurrentUser {

    // the logged-in user, or null for a guest (used on public pages)
    public User getOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof User user) {
            return user;
        }
        return null;
    }

    // the logged-in user; 401 if nobody is logged in
    public User get() {
        User user = getOrNull();
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in again.");
        }
        return user;
    }
}
