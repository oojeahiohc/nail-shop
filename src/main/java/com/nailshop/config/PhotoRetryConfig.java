package com.nailshop.config;

import com.nailshop.service.PhotoService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

// 사진 삭제 실패 시 자동 재시도
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.image.retry-enabled", havingValue = "true")
public class PhotoRetryConfig {

    private final PhotoService photoService;

    public PhotoRetryConfig(PhotoService photoService) {
        this.photoService = photoService;
    }

    // 5분 간격으로 삭제 요청된 사진의 저장소 삭제 재시도
    @Scheduled(initialDelay = 300000, fixedDelay = 300000)
    public void retry() {
        photoService.retryPending();
    }
}