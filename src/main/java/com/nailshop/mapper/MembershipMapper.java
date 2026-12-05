package com.nailshop.mapper;

import com.nailshop.domain.MembershipProduct;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MembershipMapper {

    // 전체 회원권 상품 목록 조회
    List<MembershipProduct> findAllProducts();

    // 상품 ID로 회원권 상품 조회
    MembershipProduct findProductById(@Param("id") Long id);

    // 상품명으로 회원권 상품 조회 (등록 후 생성된 ID 확인)
    MembershipProduct findProductByName(@Param("name") String name);

    // 신규 회원권 상품 등록
    int insertProduct(@Param("name") String name,
            @Param("price") Long price,
            @Param("bonusAmount") Long bonusAmount);

    // 상품 ID를 기준으로 상품명, 판매 금액, 추가 적립액 수정
    int updateProduct(@Param("id") Long id,
            @Param("name") String name,
            @Param("price") Long price,
            @Param("bonusAmount") Long bonusAmount);
}