package com.nailshop.storage;

// 공통 이미지 저장소 인터페이스
public interface ImageStorage {

    String provider();

    void save(String key, byte[] bytes, String mimeType);

    byte[] read(String key, String mimeType);

    // 이미 없는 파일도 삭제 완료로 처리
    void delete(String key);
}