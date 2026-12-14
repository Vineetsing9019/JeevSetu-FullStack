package com.jeevsetu.controllers;

import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.jeevsetu.models.Photo;
import com.jeevsetu.services.CurrentUser;
import com.jeevsetu.services.PhotoService;

// <img src="/api/photos/7">: sends the picture bytes from MySQL
@RestController
public class PhotoController {

    @Autowired
    private PhotoService photoService;

    @Autowired
    private CurrentUser currentUser;

    @GetMapping("/api/photos/{id}")
    public ResponseEntity<byte[]> photo(@PathVariable Long id) {
        Photo photo = photoService.get(id, currentUser.getOrNull());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.getContentType()))
                // "private" = only the user's own browser keeps it (no shared caches), for 1 day,
                // so a photo the admin removes does not stay saved for long
                .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS).cachePrivate())
                .body(photo.getData());
    }
}
