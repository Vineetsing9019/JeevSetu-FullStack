package com.jeevsetu.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.jeevsetu.dto.Dtos.NotificationDto;
import com.jeevsetu.services.CurrentUser;
import com.jeevsetu.services.NotificationService;

// The bell on Home (needs a login)
@RestController
@RequestMapping("/api/notifications")
@Tag(name = "Notifications", description = "The bell: alerts for the logged-in user")
public class NotificationController {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private CurrentUser currentUser;

    @Operation(summary = "My notifications")
    @GetMapping
    public List<NotificationDto> list() {
        return notificationService.list(currentUser.get());
    }

    @Operation(summary = "Number of unseen notifications")
    @GetMapping("/count")
    public Map<String, Long> count() {
        return Map.of("count", notificationService.countUnseen(currentUser.get()));
    }

    @Operation(summary = "Mark all notifications as seen")
    @PutMapping("/seen")
    public Map<String, String> seen() {
        notificationService.markAllSeen(currentUser.get());
        return Map.of("message", "ok");
    }
}
