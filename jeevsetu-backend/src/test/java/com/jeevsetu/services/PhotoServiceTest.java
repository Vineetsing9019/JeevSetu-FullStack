package com.jeevsetu.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.jeevsetu.models.Photo;
import com.jeevsetu.repositories.CaseUpdateRepository;
import com.jeevsetu.repositories.PhotoRepository;
import com.jeevsetu.repositories.RescueCaseRepository;

// The public demo keeps photos in memory: max 600 KB each, only the newest 50 uploads are kept.
// Everywhere: the file must be a real picture and not have too many pixels.
@ExtendWith(MockitoExtension.class)
class PhotoServiceTest {

    @Mock private PhotoRepository photoRepository;
    @Mock private RescueCaseRepository caseRepository;
    @Mock private CaseUpdateRepository updateRepository;

    @InjectMocks
    private PhotoService photoService;

    // only the first bytes of a JPG, then zeros: it looks like a photo but is not one
    private static MockMultipartFile fakeJpg(int size) {
        byte[] bytes = new byte[size];
        bytes[0] = (byte) 0xFF;
        bytes[1] = (byte) 0xD8;
        bytes[2] = (byte) 0xFF;
        return new MockMultipartFile("photo", "dog.jpg", "image/jpeg", bytes);
    }

    // a real picture made in memory (plain grey), as JPG or PNG
    static byte[] picture(int width, int height, String format) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }

    private static MockMultipartFile jpg() throws IOException {
        return new MockMultipartFile("photo", "dog.jpg", "image/jpeg", picture(40, 30, "jpg"));
    }

    @BeforeEach
    void publicDemo() {
        ReflectionTestUtils.setField(photoService, "publicDemo", true);
    }

    @Test
    @DisplayName("on the demo a photo over 600 KB gets 413 and nothing is saved")
    void bigPhotoOnDemo() {
        assertThatThrownBy(() -> photoService.save(fakeJpg(700 * 1024), 1L))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("600 KB");
        verify(photoRepository, never()).save(any());
    }

    @Test
    @DisplayName("a file that only starts like a JPG is refused (400)")
    void notARealPicture() {
        assertThatThrownBy(() -> photoService.save(fakeJpg(5000), 1L))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("JPG, PNG or WEBP");
        verify(photoRepository, never()).save(any());
    }

    @Test
    @DisplayName("a small file with a huge picture inside (7000 x 7000 pixels) is refused before it is opened")
    void tooManyPixels() throws IOException {
        byte[] bomb = picture(7000, 7000, "png");       // a plain picture packs very well: only a few KB
        assertThat((long) bomb.length).isLessThan(PhotoService.DEMO_MAX_BYTES);
        assertThatThrownBy(() -> photoService.save(new MockMultipartFile("photo", "big.png", "image/png", bomb), 1L))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("too large");
        verify(photoRepository, never()).save(any());
    }

    @Test
    @DisplayName("a small copy for lists is made: short side 160 px, a few KB, from a big photo too")
    void makesAThumbnail() throws IOException {
        byte[] big = picture(4000, 3000, "jpg");
        byte[] thumb = PhotoService.makeThumb(big, 4000, 3000);

        assertThat(PhotoService.imageSize(thumb)).containsExactly(213, 160);
        assertThat(thumb.length).isLessThan(20_000);
        // a photo smaller than 160 px is not blown up
        assertThat(PhotoService.imageSize(PhotoService.makeThumb(picture(40, 30, "png"), 40, 30))).containsExactly(40, 30);
    }

    @Test
    @DisplayName("on the demo the 2 oldest uploads are deleted when there are 52, and their SOS lose the photo")
    void keepsNewest50() throws IOException {
        Photo saved = new Photo("image/jpeg", new byte[0]);
        saved.setId(52L);
        when(photoRepository.save(any())).thenReturn(saved);
        List<Long> ids = new ArrayList<>();
        for (long i = 1; i <= 52; i++) ids.add(i);
        when(photoRepository.findUploadedIdsOldestFirst()).thenReturn(ids);

        assertThat(photoService.save(jpg(), 1L)).isEqualTo(52L);

        verify(caseRepository).clearPhotos(List.of(1L, 2L));
        verify(updateRepository).clearPhotos(List.of(1L, 2L));
        verify(photoRepository).deleteAllByIdInBatch(List.of(1L, 2L));
    }

    @Test
    @DisplayName("50 or fewer uploads: nothing is deleted")
    void underTheLimit() throws IOException {
        Photo saved = new Photo("image/jpeg", new byte[0]);
        saved.setId(5L);
        when(photoRepository.save(any())).thenReturn(saved);
        when(photoRepository.findUploadedIdsOldestFirst()).thenReturn(List.of(1L, 2L, 3L, 4L, 5L));

        photoService.save(jpg(), 1L);

        verify(photoRepository, never()).deleteAllByIdInBatch(anyList());
    }
}
