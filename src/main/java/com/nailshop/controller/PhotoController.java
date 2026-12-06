package com.nailshop.controller;

import com.nailshop.dto.reservation.Photo;
import com.nailshop.service.AuthService.AccountPrincipal;
import com.nailshop.service.PhotoService;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/reservations/{reservation_id}/photos")
public class PhotoController {

    private final PhotoService photoService;

    public PhotoController(PhotoService photoService) {
        this.photoService = photoService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Photo> upload(
            @PathVariable("reservation_id") Long reservationId,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal AccountPrincipal user) {
        return ResponseEntity.status(201)
                .body(photoService.upload(reservationId, file, user.getId()));
    }

    // 인증 확인 후 바이너리 응답, 브라우저 캐시 저장 금지
    @GetMapping("/{photo_id}")
    public ResponseEntity<byte[]> read(
            @PathVariable("reservation_id") Long reservationId,
            @PathVariable("photo_id") Long photoId) {
        var image = photoService.read(reservationId, photoId);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.mimeType()))
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .body(image.bytes());
    }

    @DeleteMapping("/{photo_id}")
    public ResponseEntity<Void> delete(
            @PathVariable("reservation_id") Long reservationId,
            @PathVariable("photo_id") Long photoId) {
        photoService.delete(reservationId, photoId);
        return ResponseEntity.noContent().build();
    }
}