package com.jeevsetu.config;

import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

// Finds the address of the person who sent a request (used by the rate limits).
//
// Anybody can write any "X-Forwarded-For" header, so it is only believed as far as our own proxies wrote it.
// Every proxy ADDS the address it saw to the END of the list:
//     X-Forwarded-For: <whatever the client typed>, <real client>      (1 proxy in front, e.g. Render)
// app.rate-limit.trusted-proxies = how many proxies stand in front of this server:
//     0 (your PC)  the header is ignored, the address of the connection is used
//     1            the last address in the list is used
//     2            the one before the last, and so on
@Component
public class ClientIp {

    private static final Logger log = LoggerFactory.getLogger(ClientIp.class);

    @Value("${app.rate-limit.trusted-proxies:0}")
    private int trustedProxies;

    private volatile boolean logged;        // the header's shape is written to the log once, to check the setting

    public String of(HttpServletRequest request) {
        HttpServletRequest raw = original(request);
        List<String> chain = forwardedFor(raw);
        if (!chain.isEmpty() && !logged) {
            logged = true;
            // no addresses in the log, only how many there are
            log.info("X-Forwarded-For has {} address(es) on a proxied request; app.rate-limit.trusted-proxies = {}",
                    chain.size(), trustedProxies);
        }
        if (trustedProxies <= 0 || chain.isEmpty()) {
            return raw.getRemoteAddr();
        }
        // count from the right; a list shorter than expected was written by our proxies only, so its first entry is the client
        int index = Math.max(0, chain.size() - trustedProxies);
        return chain.get(index);
    }

    // every address in every X-Forwarded-For header, in order
    private static List<String> forwardedFor(HttpServletRequest request) {
        List<String> chain = new ArrayList<>();
        Enumeration<String> headers = request.getHeaders("X-Forwarded-For");
        while (headers != null && headers.hasMoreElements()) {
            for (String part : headers.nextElement().split(",")) {
                if (!part.isBlank()) {
                    chain.add(part.trim());
                }
            }
        }
        return chain;
    }

    // Spring's forwarded-header support (server.forward-headers-strategy) wraps the request and hides
    // X-Forwarded-For from us, so we go back to the request exactly as it arrived.
    private static HttpServletRequest original(HttpServletRequest request) {
        HttpServletRequest current = request;
        while (current instanceof HttpServletRequestWrapper wrapper
                && wrapper.getRequest() instanceof HttpServletRequest inner) {
            current = inner;
        }
        return current;
    }
}
