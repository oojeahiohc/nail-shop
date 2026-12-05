package com.nailshop.mapper;

import com.nailshop.dto.customer.CustomerDetail;
import com.nailshop.dto.customer.CustomerSummary;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CustomerMapper {

    // 검색 조건에 해당하는 전체 고객 수 조회
    long count(@Param("q") String q,
            @Param("phoneQuery") String phoneQuery);

    // 이름 또는 전화번호로 고객 목록 부분 일치 검색
    List<CustomerSummary> findPage(@Param("q") String q,
            @Param("phoneQuery") String phoneQuery,
            @Param("limit") int limit,
            @Param("offset") long offset);

    // 고객 ID로 상세 정보 조회
    CustomerDetail findById(@Param("id") Long id);

    // 정규화된 전화번호로 상세 정보 조회 (등록 후 생성된 ID 확인)
    CustomerDetail findByPhone(@Param("phone") String phone);

    // 신규 고객 등록
    int insert(@Param("name") String name,
            @Param("phone") String phone,
            @Param("notes") String notes);

    // 고객 ID를 기준으로 이름, 전화번호, 특이사항 수정
    int update(@Param("id") Long id,
            @Param("name") String name,
            @Param("phone") String phone,
            @Param("notes") String notes);
}