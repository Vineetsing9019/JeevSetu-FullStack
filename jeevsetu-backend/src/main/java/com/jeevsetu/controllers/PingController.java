package com.jeevsetu.controllers;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.jeevsetu.DemoData;

// Health check: Render and the React "waking up" screen call this
@RestController
public class PingController {

    @GetMapping("/api/ping")
    public Map<String, Object> ping() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", "JeevSetu API is running");
        body.put("ready", DemoData.ready);
        return body;
    }
}
