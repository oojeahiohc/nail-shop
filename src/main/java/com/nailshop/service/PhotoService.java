package com.nailshop.service;

import com.nailshop.domain.ReservationPhoto;
import com.nailshop.dto.reservation.Photo;
import com.nailshop.exception.ApiException;
import com.nailshop.mapper.PhotoMapper;
import com.nailshop.mapper.ReservationMapper;
import com.nailshop.storage.ImageStorage;
import com.nailshop.storage.ImageValidator;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

@Service
public class PhotoService {

    private static final Logger log = LoggerFactory.getLogger(PhotoService.class);

    private final PhotoMapper photoMapper;
    private final ReservationMapper reservationMapper;
    private final ImageStorage storage;
    private final ImageValidator validator;
    private final TransactionTemplate transaction;

    public PhotoService(PhotoMapper photoMapper, ReservationMapper reservationMapper,
            ImageStorage storage, ImageValidator validator,
            PlatformTransactionManager manager) {
        this.photoMapper = photoMapper;
        this.reservationMapper = reservationMapper;
        this.storage = storage;
        this.validator = validator;
        this.transaction = new TransactionTemplate(manager);
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public record ImageContent(byte[] bytes, String mimeType) {}

    // 사진 내용 검증 후 예약 행 잠금과 최신 사진 수량 확인
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Photo upload(Long reservationId, MultipartFile file, Long userId) {
        var image = validator.validate(file);
        lockReservation(reservationId);

        if (photoMapper.count(reservationId) >= 10) {
            throw new ApiException(409, "PHOTO_LIMIT_EXCEEDED",
                    "예약당 사진은 최대 10장입니다. 삭제 실패 건은 재처리 후 다시 등록해 주세요.");
        }

        String key = UUID.randomUUID().toString();

        // DB 롤백 시 저장한 파일 정리
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status == STATUS_UNKNOWN) {
                            log.error("사진 등록 커밋 결과 미확인: provider={}, key={}",
                                    storage.provider(), key);
                            return;
                        }
                        if (status != STATUS_ROLLED_BACK) {
                            return;
                        }
                        try {
                            storage.delete(key);
                        } catch (RuntimeException e) {
                            log.error("롤백 후 사진 정리 실패: provider={}, key={}",
                                    storage.provider(), key);
                        }
                    }
                });

        // 파일 저장 성공 이후에만 메타데이터 저장
        storage.save(key, image.bytes(), image.mimeType());

        photoMapper.insert(reservationId, userId, storage.provider(), key,
                image.mimeType(), image.bytes().length);

        long id = photoMapper.lastInsertId();
        return Photo.of(requirePhoto(reservationId, id));
    }

    // 예약 소속과 삭제 요청 여부 확인 후 파일 조회
    public ImageContent read(Long reservationId, Long photoId) {
        var photo = requirePhoto(reservationId, photoId);

        if (photo.deleteRequestedAt() != null) {
            throw notFound();
        }

        requireProvider(photo);
        return new ImageContent(storage.read(photo.storageKey(), photo.mimeType()),
                photo.mimeType());
    }

    // 삭제 요청을 먼저 커밋한 뒤 실제 저장소 삭제
    public void delete(Long reservationId, Long photoId) {
        var photo = transaction.execute(status -> {
            lockReservation(reservationId);
            var found = requirePhoto(reservationId, photoId);
            photoMapper.markDelete(reservationId, photoId);
            return found;
        });

        // 저장소 삭제 실패 시 커밋된 삭제 요청 시각 보존
        finishDelete(photo);
    }

    private void finishDelete(ReservationPhoto photo) {
        requireProvider(photo);
        storage.delete(photo.storageKey());

        // 저장소 삭제 성공 이후 메타데이터 삭제
        transaction.executeWithoutResult(status -> {
            lockReservation(photo.reservationId());
            photoMapper.deleteMarked(photo.reservationId(), photo.id());
        });
    }

    // 삭제 요청된 사진만 재처리, 다른 저장소의 사진은 건너뜀
    public void retryPending() {
        for (var photo : photoMapper.findPending()) {
            if (!storage.provider().equals(photo.storageProvider())) {
                continue;
            }

            try {
                finishDelete(photo);
            } catch (RuntimeException e) {
                log.warn("사진 삭제 재처리 실패: photoId={}", photo.id());
            }
        }
    }

    private void lockReservation(Long id) {
        if (reservationMapper.lockReservation(id) == null) {
            throw new ApiException(404, "NOT_FOUND", "예약이 없습니다.");
        }
    }

    private ReservationPhoto requirePhoto(Long reservationId, Long id) {
        var photo = photoMapper.findById(reservationId, id);
        if (photo == null) {
            throw notFound();
        }
        return photo;
    }

    private void requireProvider(ReservationPhoto photo) {
        if (!storage.provider().equals(photo.storageProvider())) {
            throw new ApiException(503, "STORAGE_UNAVAILABLE",
                    "사진이 저장된 저장소를 확인해 주세요.");
        }
    }

    private ApiException notFound() {
        return new ApiException(404, "NOT_FOUND", "사진이 없습니다.");
    }
}