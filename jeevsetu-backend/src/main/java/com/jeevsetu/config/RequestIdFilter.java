package com.jeevsetu.config;

import java.io.IOException;
import java.util.UUID;

import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// Gives every request a short id, e.g. "3f9a1c2e".
//  - it is put in the MDC (a small per-thread note of the logger), so every log line written while this
//    request is handled shows the same id (see logging.pattern.correlation in application.properties)
//  - it goes back in the X-Request-Id header, so "it failed for me" can be matched with the server log
// It runs first (before security and the rate limit), so their log lines and answers carry the id too.
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Request-Id";
    public static final String MDC_KEY = "requestId";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // always our own id: a value sent by the client is never trusted or written to the log
        String id = UUID.randomUUID().toString().substring(0, 8);
        MDC.put(MDC_KEY, id);
        response.setHeader(HEADER, id);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_KEY);        // the thread serves another request next
        }
    }
}
