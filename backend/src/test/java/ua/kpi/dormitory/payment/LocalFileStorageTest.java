package ua.kpi.dormitory.payment;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** NFR-04: тип квитанції перевіряється за сигнатурою файлу, а не лише за Content-Type клієнта. */
class LocalFileStorageTest {
    private static MockMultipartFile file(String type, byte... bytes) {
        return new MockMultipartFile("receipt", "r", type, bytes);
    }

    @Test
    void acceptsRealSignatures() {
        assertTrue(LocalFileStorage.matchesSignature(file("application/pdf", "%PDF-1.4".getBytes()), "application/pdf"));
        assertTrue(LocalFileStorage.matchesSignature(file("image/jpeg", (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0), "image/jpeg"));
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        assertTrue(LocalFileStorage.matchesSignature(file("image/png", png), "image/png"));
    }

    @Test
    void rejectsSpoofedContentType() {
        assertFalse(LocalFileStorage.matchesSignature(file("application/pdf", "<html>".getBytes()), "application/pdf"));
        assertFalse(LocalFileStorage.matchesSignature(file("image/png", "%PDF-1.4".getBytes()), "image/png"));
        assertFalse(LocalFileStorage.matchesSignature(file("image/jpeg"), "image/jpeg"));
    }
}
