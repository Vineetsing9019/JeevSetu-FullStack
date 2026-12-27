package com.jeevsetu.services;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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

    // true only on the public online demo (a small free server, the database is in memory)
    @Value("${app.demo.show-code:false}")
    private boolean publicDemo;

    // The demo keeps its database in memory, on a free server with 512 MB in total (about 256 MB for Java).
    // The app makes every photo small before uploading (max 1000 px JPEG, about 200 KB), so 600 KB is plenty.
    // Worst case: 50 uploads x 600 KB = 30 MB, which always fits.
    static final long DEMO_MAX_BYTES = 600L * 1024;
    static final int DEMO_MAX_PHOTOS = 50;
    public static final String DEMO_TOO_BIG = "On the free demo a photo must be 600 KB or smaller.";

    // A tiny file can still say "I am 30,000 x 30,000 pixels" and need gigabytes to open.
    // So the real width x height is read from the file's header and very big pictures are refused.
    private static final long MAX_PIXELS = 36_000_000;       // 6000 x 6000
    private static final String TOO_MANY_PIXELS = "This photo is too large. Use one up to 6000 x 6000 pixels.";

    static {
        ImageIO.setUseCache(false);     // read pictures in memory, never through temp files on disk
    }

    // Saves the photo and returns its id. No photo (or an empty one) -> null.
    public Long save(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Photo must be 5 MB or smaller.");
        }
        if (publicDemo && file.getSize() > DEMO_MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, DEMO_TOO_BIG);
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
        // JPG and PNG: the header must be readable (so it is a real picture) and not too many pixels.
        // Java has no WEBP reader, so a WEBP is only checked by its first bytes and its file size.
        if (!type.equals("image/webp")) {
            int[] size = imageSize(bytes);
            if (size == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, WRONG_TYPE);
            }
            if ((long) size[0] * size[1] > MAX_PIXELS) {
                throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, TOO_MANY_PIXELS);
            }
        }
        Long id = photoRepository.save(new Photo(type, bytes)).getId();
        if (publicDemo) {
            keepNewestOnDemo();
        }
        return id;
    }

    // The demo keeps its database in memory (512 MB server). So it keeps only the newest 50 uploaded photos:
    // older ones are deleted and their SOS / timeline line simply shows no photo. Sample photos are never deleted.
    private void keepNewestOnDemo() {
        List<Long> ids = photoRepository.findUploadedIdsOldestFirst();
        if (ids.size() <= DEMO_MAX_PHOTOS) {
            return;
        }
        List<Long> old = new ArrayList<>(ids.subList(0, ids.size() - DEMO_MAX_PHOTOS));
        caseRepository.clearPhotos(old);
        updateRepository.clearPhotos(old);
        photoRepository.deleteAllByIdInBatch(old);
    }

    // deletes one photo (its timeline update was deleted)
    public void delete(Long id) {
        if (id != null) {
            photoRepository.deleteById(id);
        }
    }

    // Saves bytes we already trust (the demo photos)
    public Long saveBytes(byte[] bytes) {
        Photo photo = new Photo(imageType(bytes), bytes);
        photo.setDemo(true);
        return photoRepository.save(photo).getId();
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

    // { width, height } read from the picture's header only (the pixels are not loaded). Not a picture -> null.
    static int[] imageSize(byte[] bytes) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                return new int[] { reader.getWidth(0), reader.getHeight(0) };
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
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
