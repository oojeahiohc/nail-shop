package com.nailshop.mapper;

import com.nailshop.domain.ServiceItem;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ServiceMapper {

    // 전체 시술 항목 목록 조회
    List<ServiceItem> findAll();

    // 시술 ID로 항목 조회
    ServiceItem findById(@Param("id") Long id);

    // 시술명으로 항목 조회 (등록 후 생성된 ID 확인)
    ServiceItem findByName(@Param("name") String name);

    // 신규 시술 항목 등록
    int insert(@Param("name") String name,
            @Param("price") Long price,
            @Param("durationMinutes") Integer durationMinutes);

    // 시술 ID를 기준으로 시술명, 가격, 소요 시간 수정
    int update(@Param("id") Long id,
            @Param("name") String name,
            @Param("price") Long price,
            @Param("durationMinutes") Integer durationMinutes);
}