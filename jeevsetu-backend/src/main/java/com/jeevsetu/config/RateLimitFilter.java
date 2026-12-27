package com.jeevsetu.config;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// Rate limiting with Bucket4j: a "bucket" of tokens for each kind of request.
// Every request takes one token; tokens come back slowly. An empty bucket -> 429 "Too many requests"
// with a Retry-After header (seconds to wait). This stops password guessing and spam SOS.
//
//   kind of request                                    limit               counted per
//   login                                              10 a minute         address (IP)
//   register, verify-email, resend-code,
//   forgot-password, reset-password (each)             5 in 10 minutes     address (IP)
//   send an SOS (POST /api/cases)                      5 in 10 minutes     person
//   a timeline update with a photo                    10 in 10 minutes     person
//   everything else                                  120 a minute          person
//
// "person" = the logged-in user; a guest (no login) is counted by address.
// So a whole class behind one Wi-Fi does not share one bucket, and the strict login limits stay per address.
// It runs after Spring Security, so the browser can read the 429 answer (CORS) and we know who is logged in.
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    // a bucket and when it was last used (old ones are thrown away, see cleanUp)
    private static class Entry {
        final Bucket bucket;
        volatile long lastUsed = System.currentTimeMillis();

        Entry(Bucket bucket) {
            this.bucket = bucket;
        }
    }

    // never more than this many buckets in memory, even if very many different addresses call
    static final int MAX_BUCKETS = 50_000;

    private final Map<String, Entry> buckets = new ConcurrentHashMap<>();

    @Value("${app.rate-limit.enabled:true}")
    private boolean enabled;

    @Autowired
    private ClientIp clientIp;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!enabled || "OPTIONS".equals(request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }
        String group = group(request);
        String key = who(request, group) + " " + group;

        if (buckets.size() >= MAX_BUCKETS && !buckets.containsKey(key)) {
            forgetIdle(60_000);                 // full: first drop buckets nobody used in the last minute
            if (buckets.size() >= MAX_BUCKETS) {
                key = "overflow " + group;      // still full: new callers share one bucket, known callers keep theirs
            }
        }
        Entry entry = buckets.computeIfAbsent(key, k -> new Entry(newBucket(group)));
        entry.lastUsed = System.currentTimeMillis();

        ConsumptionProbe probe = entry.bucket.tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            chain.doFilter(request, response);
            return;
        }
        long seconds = Math.max(1, (probe.getNanosToWaitForRefill() + 999_999_999L) / 1_000_000_000L);
        response.setStatus(429);
        response.setHeader("Retry-After", String.valueOf(seconds));
        response.setCharacterEncoding("UTF-8");   // else Tomcat writes ISO-8859-1 and a non-English letter breaks
        response.setContentType("application/problem+json");
        response.getWriter().write(GlobalExceptionHandler.problemJson(429,
                "Too many requests. Please wait " + seconds + " seconds and try again."));
    }

    // Which limit this request counts against. Always one of a few fixed names, never the path itself.
    static String group(HttpServletRequest request) {
        String path = path(request);
        if (!"POST".equals(request.getMethod())) {
            return "other";
        }
        if (path.startsWith("/api/auth/")) {
            switch (path) {
                case "/api/auth/login":           return "login";
                case "/api/auth/register":        return "register";
                case "/api/auth/verify-email":    return "verify-email";
                case "/api/auth/resend-code":     return "resend-code";
                case "/api/auth/forgot-password": return "forgot-password";
                case "/api/auth/reset-password":  return "reset-password";
                default:                          return "auth-other";
            }
        }
        if (path.equals("/api/cases")) {
            return "sos";
        }
        // a timeline update that carries a photo (a text-only update is far below 8 KB)
        if (path.endsWith("/updates") && (request.getContentLengthLong() < 0 || request.getContentLengthLong() > 8192)) {
            return "photo";
        }
        return "other";
    }

    // The path the way Spring matches it: already decoded ("/api/auth/%6cogin" -> "/api/auth/login"),
    // so the same address can't be written in different ways to get a fresh bucket each time.
    static String path(HttpServletRequest request) {
        String servletPath = request.getServletPath() == null ? "" : request.getServletPath();
        String pathInfo = request.getPathInfo() == null ? "" : request.getPathInfo();
        return servletPath + pathInfo;
    }

    // Whose bucket: the address for login and the code steps (the strict ones), the logged-in person for the rest.
    private String who(HttpServletRequest request, String group) {
        boolean authStep = path(request).startsWith("/api/auth/");
        if (!authStep) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
                return "user:" + auth.getName();        // set by JwtTokenFilter from a valid token
            }
        }
        return "ip:" + clientIp.of(request);
    }

    private static Bucket newBucket(String group) {
        if (group.equals("login")) {
            return Bucket.builder().addLimit(limit -> limit.capacity(10).refillGreedy(10, Duration.ofMinutes(1))).build();
        }
        if (group.equals("other")) {
            return Bucket.builder().addLimit(limit -> limit.capacity(120).refillGreedy(120, Duration.ofMinutes(1))).build();
        }
        if (group.equals("photo")) {
            return Bucket.builder().addLimit(limit -> limit.capacity(10).refillGreedy(10, Duration.ofMinutes(10))).build();
        }
        // auth code steps and sending an SOS
        return Bucket.builder().addLimit(limit -> limit.capacity(5).refillGreedy(5, Duration.ofMinutes(10))).build();
    }

    // every 5 minutes: forget buckets not used for 15 minutes (they would be full again anyway)
    @Scheduled(fixedDelay = 5 * 60_000)
    public void cleanUp() {
        forgetIdle(15 * 60_000);
    }

    private void forgetIdle(long idleMillis) {
        long tooOld = System.currentTimeMillis() - idleMillis;
        buckets.values().removeIf(e -> e.lastUsed < tooOld);
    }

    int size() {
        return buckets.size();
    }
}
