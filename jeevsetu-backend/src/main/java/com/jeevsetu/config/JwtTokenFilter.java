package com.jeevsetu.config;

import java.io.IOException;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.jeevsetu.models.User;
import com.jeevsetu.repositories.UserRepository;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// Runs before every request: if there is a valid "Bearer <token>", the user is logged in for this request.
// A token is treated like no token when:
//  - the user is blocked, or
//  - the token was made before the user's last password change or reset (a lost phone is logged out).
// The user is read from the database ONCE here and kept for the whole request (CurrentUser gives it to the controllers).
@Component
public class JwtTokenFilter extends OncePerRequestFilter {

    @Autowired
    private JwtTokenUtil jwtTokenUtil;

    @Autowired
    private UserRepository userRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (header != null && header.startsWith("Bearer ")) {
            Claims claims = jwtTokenUtil.getClaims(header.substring(7).trim());
            if (claims != null && claims.getSubject() != null) {
                // the token holds the email as it is saved (lower case), so this uses the unique index on email
                Optional<User> found = userRepository.findByEmail(claims.getSubject());
                // a deleted user (not found) is treated as not logged in
                if (found.isPresent() && found.get().isActive() && !madeBeforePasswordChange(claims, found.get())) {
                    User user = found.get();
                    // "principal" = who is logged in: our own User object. ROLE_USER or ROLE_ADMIN decides what they may open.
                    UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                            user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            }
        }
        chain.doFilter(request, response);
    }

    // true if the token was made before the password was last changed (so it is an old token)
    private boolean madeBeforePasswordChange(Claims claims, User user) {
        if (user.getPasswordChangedAt() == null || claims.getIssuedAt() == null) {
            return false;
        }
        Date changedAt = Date.from(user.getPasswordChangedAt().atZone(ZoneId.systemDefault()).toInstant());
        return claims.getIssuedAt().before(changedAt);
    }
}
