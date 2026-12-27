package com.jeevsetu.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.jeevsetu.models.User;
import com.jeevsetu.repositories.UserRepository;

// Spring Security asks this class: "who is this email?"
@Service
public class MyUserDetailsService implements UserDetailsService {

    @Autowired
    private UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmail(email == null ? "" : email.trim().toLowerCase())
                .orElseThrow(() -> new UsernameNotFoundException("No account with this email"));
        return toDetails(user);
    }

    // our User -> the UserDetails object Spring Security works with
    public UserDetails toDetails(User user) {
        return org.springframework.security.core.userdetails.User
                .withUsername(user.getEmail())
                .password(user.getPassword())
                .roles(user.getRole().name())       // becomes ROLE_USER or ROLE_ADMIN
                .disabled(!user.isActive())         // blocked users cannot use the app
                .build();
    }
}
