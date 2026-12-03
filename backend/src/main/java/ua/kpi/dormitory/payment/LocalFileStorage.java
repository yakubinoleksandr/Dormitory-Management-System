package ua.kpi.dormitory.payment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import ua.kpi.dormitory.common.ApiException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

@Component
public class LocalFileStorage implements FileStorage {
    private static final Map<String, String> EXTENSIONS = Map.of(
            "application/pdf", ".pdf", "image/jpeg", ".jpg", "image/png", ".png");
    private final Path root;

    public LocalFileStorage(@Value("${app.storage.receipts-dir}") String dir) {
        this.root = Path.of(dir).toAbsolutePath().normalize();
    }

    @Override
    public String store(MultipartFile file) {
        String ext = EXTENSIONS.get(file.getContentType());
        if (ext == null) {
            throw ApiException.badRequest("Дозволені типи квитанцій: PDF, JPEG, PNG");
        }
        // Content-Type задає клієнт, тому звіряємо його з фактичною сигнатурою файлу (NFR-04)
        if (!matchesSignature(file, file.getContentType())) {
            throw ApiException.badRequest("Вміст файлу не відповідає типу PDF, JPEG або PNG");
        }
        String name = UUID.randomUUID() + ext;   // ім'я не залежить від імені, надісланого користувачем
        try {
            Files.createDirectories(root);
            file.transferTo(root.resolve(name));
        } catch (IOException e) {
            throw new IllegalStateException("Не вдалося зберегти файл", e);
        }
        return name;
    }

    /** Перші байти файлу: %PDF, FF D8 FF (JPEG), 89 50 4E 47 0D 0A 1A 0A (PNG). */
    static boolean matchesSignature(MultipartFile file, String contentType) {
        byte[] head = new byte[8];
        int n;
        try (InputStream in = file.getInputStream()) {
            n = in.readNBytes(head, 0, head.length);
        } catch (IOException e) {
            return false;
        }
        return switch (contentType) {
            case "application/pdf" -> startsWith(head, n, 0x25, 0x50, 0x44, 0x46);
            case "image/jpeg" -> startsWith(head, n, 0xFF, 0xD8, 0xFF);
            case "image/png" -> startsWith(head, n, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A);
            default -> false;
        };
    }

    private static boolean startsWith(byte[] head, int length, int... signature) {
        if (length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if ((head[i] & 0xFF) != signature[i]) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void delete(String relativePath) {
        try {
            Files.deleteIfExists(root.resolve(relativePath).normalize());
        } catch (IOException ignored) {
            // файл без запису в БД не критичний; очищується обслуговуванням
        }
    }

    @Override
    public Resource load(String relativePath) {
        Path file = root.resolve(relativePath).normalize();
        if (!file.startsWith(root) || !Files.isReadable(file)) {
            throw ApiException.notFound("Файл квитанції не знайдено");
        }
        return new FileSystemResource(file);
    }
}
