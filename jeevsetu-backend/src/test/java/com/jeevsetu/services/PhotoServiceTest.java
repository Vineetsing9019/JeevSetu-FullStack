package com.jeevsetu.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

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

// The public demo keeps photos in memory: max 2 MB each, only the newest 150 uploads are kept
@ExtendWith(MockitoExtension.class)
class PhotoServiceTest {

    @Mock private PhotoRepository photoRepository;
    @Mock private RescueCaseRepository caseRepository;
    @Mock private CaseUpdateRepository updateRepository;

    @InjectMocks
    private PhotoService photoService;

    // the first bytes of a JPG, then zeros
    private static MockMultipartFile jpg(int size) {
        byte[] bytes = new byte[size];
        bytes[0] = (byte) 0xFF;
        bytes[1] = (byte) 0xD8;
        bytes[2] = (byte) 0xFF;
        return new MockMultipartFile("photo", "dog.jpg", "image/jpeg", bytes);
    }

    @BeforeEach
    void publicDemo() {
        ReflectionTestUtils.setField(photoService, "publicDemo", true);
    }

    @Test
    @DisplayName("on the demo a photo over 2 MB gets 413 and nothing is saved")
    void bigPhotoOnDemo() {
        assertThatThrownBy(() -> photoService.save(jpg(3 * 1024 * 1024)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("2 MB");
        verify(photoRepository, never()).save(any());
    }

    @Test
    @DisplayName("on the demo the 2 oldest uploads are deleted when there are 152, and their SOS lose the photo")
    void keepsNewest150() {
        Photo saved = new Photo("image/jpeg", new byte[0]);
        saved.setId(152L);
        when(photoRepository.save(any())).thenReturn(saved);
        List<Long> ids = new ArrayList<>();
        for (long i = 1; i <= 152; i++) ids.add(i);
        when(photoRepository.findUploadedIdsOldestFirst()).thenReturn(ids);

        assertThat(photoService.save(jpg(1000))).isEqualTo(152L);

        verify(caseRepository).clearPhotos(List.of(1L, 2L));
        verify(updateRepository).clearPhotos(List.of(1L, 2L));
        verify(photoRepository).deleteAllByIdInBatch(List.of(1L, 2L));
    }

    @Test
    @DisplayName("150 or fewer uploads: nothing is deleted")
    void underTheLimit() {
        Photo saved = new Photo("image/jpeg", new byte[0]);
        saved.setId(5L);
        when(photoRepository.save(any())).thenReturn(saved);
        when(photoRepository.findUploadedIdsOldestFirst()).thenReturn(List.of(1L, 2L, 3L, 4L, 5L));

        photoService.save(jpg(1000));

        verify(photoRepository, never()).deleteAllByIdInBatch(anyList());
    }
}
