package com.jeevsetu.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.jeevsetu.models.User;
import com.jeevsetu.repositories.UserRepository;

// Finds the logged-in user of this request (set by JwtTokenFilter)
@Component
public class CurrentUser {

    @Autowired
    private UserRepository userRepository;

    // the logged-in user, or null for a guest (used on public pages)
    public User getOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserDetails)) {
            return null;
        }
        UserDetails details = (UserDetails) auth.getPrincipal();
        return userRepository.findByEmailIgnoreCase(details.getUsername()).orElse(null);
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
