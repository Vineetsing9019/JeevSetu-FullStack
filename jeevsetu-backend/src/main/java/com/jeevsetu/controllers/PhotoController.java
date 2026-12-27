package com.jeevsetu.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.jeevsetu.models.User;
import com.jeevsetu.repositories.PhotoRepository.PhotoView;
import com.jeevsetu.services.CurrentUser;
import com.jeevsetu.services.PhotoService;

// <img src="/api/photos/7"> sends the photo from MySQL, <img src="/api/photos/7?size=thumb"> its small copy for lists.
//
// A photo never changes after it is saved, so the browser may keep it for a year without asking again
// ("immutable"). The ETag is the photo's name tag: if the browser asks "do I still have the right one?"
// (If-None-Match), the answer is 304 Not Modified with no picture bytes.
// A photo of a removed SOS (only its reporter and the admin can load it) is never kept: "no-store".
@RestController
@Tag(name = "Photos", description = "SOS photos stored in the database (public)")
@SecurityRequirements()   // public: no token needed
public class PhotoController {

    @Autowired
    private PhotoService photoService;

    @Autowired
    private CurrentUser currentUser;

    @Operation(summary = "Photo bytes (JPEG/PNG/WEBP). size=thumb gives the small copy for lists (JPEG, short side 160 px)")
    @GetMapping("/api/photos/{id}")
    public ResponseEntity<byte[]> photo(@PathVariable Long id,
                                        @RequestParam(required = false) String size,
                                        @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch) {
        boolean thumb = "thumb".equalsIgnoreCase(size);
        String etag = "\"" + id + (thumb ? "-thumb" : "") + "\"";
        boolean browserHasIt = ifNoneMatch != null && ifNoneMatch.contains(etag);
        User viewer = currentUser.getOrNull();

        // one query either way; when the browser already has the picture, its bytes are not even read
        PhotoView photo = photoService.get(id, thumb, !browserHasIt, viewer);
        CacheControl cache = photo.getHidden() ? CacheControl.noStore()
                : CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic().immutable();
        if (browserHasIt) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(etag).cacheControl(cache).build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.getContentType()))
                .eTag(etag)
                .cacheControl(cache)
                .body(photo.getBytes());
    }
}
