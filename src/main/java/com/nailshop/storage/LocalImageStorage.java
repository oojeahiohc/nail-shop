package com.nailshop.storage;

import com.nailshop.exception.ApiException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

// 비공개 로컬 사진 저장소
@Component
@ConditionalOnProperty(name = "app.storage.type", havingValue = "LOCAL")
public class LocalImageStorage implements ImageStorage {

    private final String rootValue;

    public LocalImageStorage(@Value("${app.image.root:}") String rootValue) {
        this.rootValue = rootValue;
    }

    @Override
    public String provider() {
        return "LOCAL";
    }

    // 원본 파일명 대신 서버에서 생성한 UUID만 경로에 사용
    private Path path(String key) throws IOException {
        if (rootValue.isBlank() || !Path.of(rootValue).isAbsolute()
                || !UUID.fromString(key).toString().equals(key)) {
            throw unavailable();
        }

        Path root = Path.of(rootValue).normalize();
        Files.createDirectories(root);
        Path target = root.resolve(key);

        if (Files.isSymbolicLink(target)) {
            throw unavailable();
        }
        return target;
    }

    @Override
    public void save(String key, byte[] bytes, String mimeType) {
        try {
            Files.write(path(key), bytes, StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
        } catch (IOException | IllegalArgumentException e) {
            throw unavailable();
        }
    }

    @Override
    public byte[] read(String key, String mimeType) {
        try (var input = Files.newInputStream(path(key), LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = input.readNBytes(ImageValidator.MAX_BYTES + 1);
            if (bytes.length == 0 || bytes.length > ImageValidator.MAX_BYTES) {
                throw unavailable();
            }
            return bytes;
        } catch (IOException | IllegalArgumentException e) {
            throw unavailable();
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(path(key));
        } catch (IOException | IllegalArgumentException e) {
            throw unavailable();
        }
    }

    private ApiException unavailable() {
        return new ApiException(503, "STORAGE_UNAVAILABLE",
                "사진 저장소에 접근할 수 없습니다.");
    }
}