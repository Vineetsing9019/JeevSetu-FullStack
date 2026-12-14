package com.jeevsetu.services;

import java.io.IOException;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.jeevsetu.models.CaseUpdate;
import com.jeevsetu.models.Photo;
import com.jeevsetu.models.RescueCase;
import com.jeevsetu.models.User;
import com.jeevsetu.repositories.CaseUpdateRepository;
import com.jeevsetu.repositories.PhotoRepository;
import com.jeevsetu.repositories.RescueCaseRepository;

// Saves photos inside MySQL (photos table) and reads them back
@Service
public class PhotoService {

    private static final long MAX_BYTES = 5L * 1024 * 1024;      // 5 MB
    private static final String WRONG_TYPE = "Photo must be a JPG, PNG or WEBP image.";

    @Autowired
    private PhotoRepository photoRepository;

    @Autowired
    private RescueCaseRepository caseRepository;

    @Autowired
    private CaseUpdateRepository updateRepository;

    // Saves the photo and returns its id. No photo (or an empty one) -> null.
    public Long save(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Photo must be 5 MB or smaller.");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, WRONG_TYPE);
        }
        // look at the first bytes of the file, not only at its name, to be sure it is a real image
        String type = imageType(bytes);
        if (type == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, WRONG_TYPE);
        }
        return photoRepository.save(new Photo(type, bytes)).getId();
    }

    // Saves bytes we already trust (the demo photos)
    public Long saveBytes(byte[] bytes) {
        return photoRepository.save(new Photo(imageType(bytes), bytes)).getId();
    }

    // GET /api/photos/{id}. A photo of an SOS the admin removed is hidden ("not found")
    // from everyone except that SOS's reporter and the admin. A photo that belongs to no SOS is hidden too.
    public Photo get(Long id, User viewer) {
        if (!canSee(id, viewer)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Photo not found.");
        }
        return photoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Photo not found."));
    }

    private boolean canSee(Long photoId, User viewer) {
        // 1) the main photo of an SOS
        Optional<RescueCase> owner = caseRepository.findFirstByPhotoId(photoId);
        // 2) or a photo in an SOS timeline update
        if (owner.isEmpty()) {
            Optional<CaseUpdate> update = updateRepository.findFirstByPhotoId(photoId);
            if (update.isPresent()) {
                owner = Optional.of(update.get().getRescueCase());
            }
        }
        if (owner.isEmpty()) {
            return viewer != null && viewer.isAdmin();
        }
        RescueCase c = owner.get();
        if (!c.isRemoved()) {
            return true;                // live SOS: the photo is public, like the SOS itself
        }
        boolean isReporter = viewer != null && c.getReporter() != null && c.getReporter().getId().equals(viewer.getId());
        return isReporter || (viewer != null && viewer.isAdmin());
    }

    // JPG starts with FF D8 FF, PNG with 89 'P' 'N' 'G', WEBP with "RIFF....WEBP". Anything else -> null.
    private String imageType(byte[] b) {
        if (b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length > 4 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        if (b.length > 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        return null;
    }
}
