package com.nailshop.storage;

import com.nailshop.exception.ApiException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

// 사진 크기 및 실제 JPEG와 PNG 내용 검증
@Component
public class ImageValidator {

    public static final int MAX_BYTES = 5 * 1024 * 1024;

    public record ValidImage(byte[] bytes, String mimeType) {}

    public ValidImage validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(400, "INVALID_INPUT", "사진을 선택해 주세요.");
        }

        if (file.getSize() > MAX_BYTES) {
            throw new ApiException(413, "FILE_TOO_LARGE",
                    "사진은 파일당 5MB 이하여야 합니다.");
        }

        String declared = file.getContentType();
        if (!"image/jpeg".equals(declared) && !"image/png".equals(declared)) {
            throw unsupported();
        }

        try {
            byte[] bytes = file.getBytes();

            try (var input = new MemoryCacheImageInputStream(
                    new ByteArrayInputStream(bytes))) {
                var readers = ImageIO.getImageReaders(input);
                if (!readers.hasNext()) {
                    throw unsupported();
                }

                var reader = readers.next();
                try {
                    String format = reader.getFormatName();
                    String actual = switch (format.toLowerCase(java.util.Locale.ROOT)) {
                        case "jpeg", "jpg" -> "image/jpeg";
                        case "png" -> "image/png";
                        default -> "";
                    };

                    if (!declared.equals(actual)) {
                        throw unsupported();
                    }

                    reader.setInput(input, true, true);

                    // 축소 샘플링으로 디코딩 과정의 메모리 할당량 완화
                    int width = reader.getWidth(0);
                    int height = reader.getHeight(0);
                    int sampling = (int) Math.max(1L,
                            (Math.max(width, height) + 2047L) / 2048L);
                    var param = reader.getDefaultReadParam();
                    param.setSourceSubsampling(sampling, sampling, 0, 0);

                    // 헤더뿐 아니라 실제 이미지 디코딩 가능 여부 확인
                    boolean[] warning = { false };
                    reader.addIIOReadWarningListener((source, message) -> warning[0] = true);
                    var image = reader.read(0, param);
                    if (image == null || warning[0]) {
                        throw unsupported();
                    }
                    image.flush();

                    return new ValidImage(bytes, actual);
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            throw unsupported();
        }
    }

    private ApiException unsupported() {
        return new ApiException(415, "UNSUPPORTED_IMAGE",
                "정상적인 JPEG 또는 PNG 사진만 등록할 수 있습니다.");
    }
}