package com.nailshop.storage;

import com.cloudinary.Cloudinary;
import com.nailshop.exception.ApiException;
import java.net.URI;
import java.net.HttpURLConnection;
import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

// Cloudinary 인증 기반 사진 등록, 조회 및 삭제
@Component
@ConditionalOnProperty(name = "app.storage.type", havingValue = "CLOUDINARY")
public class CloudinaryImageStorage implements ImageStorage {

    private final Cloudinary cloudinary;

    public CloudinaryImageStorage(
            @Value("${CLOUDINARY_CLOUD_NAME}") String name,
            @Value("${CLOUDINARY_API_KEY}") String apiKey,
            @Value("${CLOUDINARY_API_SECRET}") String apiSecret) {
        if (name.isBlank() || apiKey.isBlank() || apiSecret.isBlank()) {
            throw new IllegalStateException("Cloudinary 환경 변수를 확인해 주세요.");
        }
        cloudinary = new Cloudinary(Map.of(
                "cloud_name", name, "api_key", apiKey,
                "api_secret", apiSecret, "secure", true));
    }

    @Override
    public String provider() {
        return "CLOUDINARY";
    }

    private String publicId(String key) {
        return "nail-shop/" + key;
    }

    @Override
    public void save(String key, byte[] bytes, String mimeType) {
        try {
            // 서명된 서버 업로드, 공개 delivery 유형 사용 금지
            var result = cloudinary.uploader().upload(bytes, Map.of(
                    "public_id", publicId(key),
                    "resource_type", "image",
                    "type", "authenticated",
                    "overwrite", false));

            if (!publicId(key).equals(result.get("public_id"))
                    || !"authenticated".equals(result.get("type"))) {
                throw unavailable();
            }
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw unavailable();
        }
    }

    @Override
    public byte[] read(String key, String mimeType) {
        try {
            String format = "image/png".equals(mimeType) ? "png" : "jpg";

            // 만료되는 인증 다운로드 URL은 서버 내부에서만 사용
            String url = cloudinary.privateDownload(publicId(key), format, Map.of(
                    "resource_type", "image",
                    "type", "authenticated",
                    "expires_at", Instant.now().plusSeconds(60).getEpochSecond()));

            var http = (HttpURLConnection) URI.create(url).toURL().openConnection();
            http.setConnectTimeout(10000);
            http.setReadTimeout(20000);
            http.setInstanceFollowRedirects(false);

            try {
                if (http.getResponseCode() != 200) {
                    throw unavailable();
                }

                try (var input = http.getInputStream()) {
                    byte[] bytes = input.readNBytes(ImageValidator.MAX_BYTES + 1);
                    if (bytes.length == 0 || bytes.length > ImageValidator.MAX_BYTES) {
                        throw unavailable();
                    }
                    return bytes;
                }
            } finally {
                http.disconnect();
            }
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw unavailable();
        }
    }

    @Override
    public void delete(String key) {
        try {
            var result = cloudinary.uploader().destroy(publicId(key), Map.of(
                    "resource_type", "image",
                    "type", "authenticated",
                    "invalidate", true));

            // 이미 삭제된 경우에도 재처리 성공으로 판단
            if (!"ok".equals(result.get("result"))
                    && !"not found".equals(result.get("result"))) {
                throw unavailable();
            }
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw unavailable();
        }
    }

    private ApiException unavailable() {
        // 서명 URL 및 인증 정보는 오류 응답에 포함하지 않음
        return new ApiException(503, "STORAGE_UNAVAILABLE",
                "사진 저장소에 접근할 수 없습니다.");
    }
}