package com.jeevsetu.config;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// Rate limiting with Bucket4j: each IP address gets a "bucket" of tokens for each kind of request.
// Every request takes one token; tokens come back slowly. An empty bucket -> 429 "Too many requests"
// with a Retry-After header (seconds to wait). This stops password guessing and spam SOS.
//   login                                             10 a minute
//   register, verify-email, resend-code,
//   forgot-password, reset-password (each)             5 in 10 minutes
//   send an SOS (POST /api/cases)                      5 in 10 minutes
//   a timeline update with a photo                    10 in 10 minutes
//   everything else                                  120 a minute
// It runs after Spring Security's CORS step, so the browser can still read the 429 answer.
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

    // never more than this many buckets in memory, even if very many different IPs call
    private static final int MAX_BUCKETS = 50_000;

    private final Map<String, Entry> buckets = new ConcurrentHashMap<>();

    @Value("${app.rate-limit.enabled:true}")
    private boolean enabled;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!enabled || "OPTIONS".equals(request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }
        String group = group(request);
        if (buckets.size() >= MAX_BUCKETS) {
            buckets.clear();            // safety net: memory can't grow forever
        }
        Entry entry = buckets.computeIfAbsent(clientIp(request) + " " + group, key -> new Entry(newBucket(group)));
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

    // which limit this request counts against
    static String group(HttpServletRequest request) {
        String path = request.getRequestURI();
        boolean post = "POST".equals(request.getMethod());
        if (post && path.equals("/api/auth/login")) {
            return "login";
        }
        if (post && path.startsWith("/api/auth/")) {
            return path;                // each code / password step has its own bucket
        }
        if (post && path.equals("/api/cases")) {
            return "sos";
        }
        // a timeline update that carries a photo (a text-only update is far below 8 KB)
        if (post && path.endsWith("/updates") && (request.getContentLengthLong() < 0 || request.getContentLengthLong() > 8192)) {
            return "photo";
        }
        return "other";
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

    // The online server sits behind Render's proxy, so the real address is the first one in X-Forwarded-For
    static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    // every 5 minutes: forget buckets not used for 15 minutes (they would be full again anyway)
    @Scheduled(fixedDelay = 5 * 60_000)
    public void cleanUp() {
        long tooOld = System.currentTimeMillis() - 15 * 60_000;
        buckets.values().removeIf(e -> e.lastUsed < tooOld);
    }

    int size() {
        return buckets.size();
    }
}
