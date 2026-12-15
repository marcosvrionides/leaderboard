package com.leaderboard.backend;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PhotoResizeMigrationTests {

    private static MatchPhoto photo(String id, int w, int h) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB), "jpg", out);
        MatchPhoto p = new MatchPhoto();
        p.setId(id);
        p.setWidth(w);
        p.setHeight(h);
        p.setData(out.toByteArray());
        return p;
    }

    private static PhotoResizeMigration migration(PhotoRepository photos) {
        return new PhotoResizeMigration(photos, new TransactionTemplate(mock(PlatformTransactionManager.class)));
    }

    @Test
    void oldLargePhotosAreShrunk() throws IOException {
        PhotoRepository photos = mock(PhotoRepository.class);
        MatchPhoto big = photo("big", 1600, 1200);
        when(photos.findIdsLargerThan(1280)).thenReturn(List.of("big"));
        when(photos.findById("big")).thenReturn(Optional.of(big));

        migration(photos).run();

        assertEquals(1280, big.getWidth());
        assertEquals(960, big.getHeight());
        assertTrue(PhotoProcessor.isJpeg(big.getData()));
        verify(photos).save(big);
    }

    @Test
    void nothingToDoWhenAllPhotosAreSmall() {
        PhotoRepository photos = mock(PhotoRepository.class);
        when(photos.findIdsLargerThan(1280)).thenReturn(List.of());

        migration(photos).run();

        verify(photos, never()).findById(any());
        verify(photos, never()).save(any());
    }

    @Test
    void aBrokenPhotoDoesNotStopTheOthersOrStartup() throws IOException {
        PhotoRepository photos = mock(PhotoRepository.class);
        MatchPhoto broken = photo("broken", 1600, 1200);
        broken.setData(new byte[]{1, 2, 3});
        MatchPhoto big = photo("big", 2000, 1000);
        when(photos.findIdsLargerThan(1280)).thenReturn(List.of("broken", "big"));
        when(photos.findById("broken")).thenReturn(Optional.of(broken));
        when(photos.findById("big")).thenReturn(Optional.of(big));

        assertDoesNotThrow(() -> migration(photos).run());

        assertEquals(1600, broken.getWidth(), "left as it was");
        assertEquals(1280, big.getWidth());
    }
}
