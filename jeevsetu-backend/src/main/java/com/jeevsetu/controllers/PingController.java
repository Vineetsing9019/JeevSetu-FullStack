package com.jeevsetu.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.jeevsetu.DemoData;

// Health check: Render and the React "waking up" screen call this
@RestController
@Tag(name = "Health", description = "Health check")
@SecurityRequirements()   // public: no token needed
public class PingController {

    @Operation(summary = "Is the API running?")
    @GetMapping("/api/ping")
    public Map<String, Object> ping() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", "JeevSetu API is running");
        body.put("ready", DemoData.ready);
        return body;
    }
}
