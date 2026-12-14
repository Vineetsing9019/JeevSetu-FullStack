package com.jeevsetu.config;

import java.io.IOException;
import java.time.ZoneId;
import java.util.Date;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.jeevsetu.models.User;
import com.jeevsetu.repositories.UserRepository;
import com.jeevsetu.services.MyUserDetailsService;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// Runs before every request: if there is a valid "Bearer <token>", the user is logged in for this request.
// A token is treated like no token when:
//  - the user is blocked, or
//  - the token was made before the user's last password change or reset (a lost phone is logged out).
@Component
public class JwtTokenFilter extends OncePerRequestFilter {

    @Autowired
    private JwtTokenUtil jwtTokenUtil;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MyUserDetailsService myUserDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (header != null && header.startsWith("Bearer ")) {
            Claims claims = jwtTokenUtil.getClaims(header.substring(7).trim());
            if (claims != null && claims.getSubject() != null) {
                Optional<User> found = userRepository.findByEmailIgnoreCase(claims.getSubject());
                // a deleted user (not found) is treated as not logged in
                if (found.isPresent() && found.get().isActive() && !madeBeforePasswordChange(claims, found.get())) {
                    UserDetails user = myUserDetailsService.toDetails(found.get());
                    UsernamePasswordAuthenticationToken auth =
                            new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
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
