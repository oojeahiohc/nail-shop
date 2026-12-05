package com.nailshop.service;

import com.nailshop.dto.common.Page;
import com.nailshop.dto.customer.CustomerDetail;
import com.nailshop.dto.customer.CustomerRequest;
import com.nailshop.dto.customer.CustomerSummary;
import com.nailshop.exception.ApiException;
import com.nailshop.mapper.CustomerMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerMapper customerMapper;

    public CustomerService(CustomerMapper customerMapper) {
        this.customerMapper = customerMapper;
    }

    // 고객 목록 및 부분 일치 검색 (20건 단위)
    @Transactional(readOnly = true)
    public Page<CustomerSummary> getCustomers(String q, int page) {
        if (page < 1) {
            throw new ApiException(400, "INVALID_INPUT", "페이지는 1 이상이어야 합니다.");
        }

        String keyword = q == null ? "" : q.strip();

        // 이름 검색은 원본 검색어, 전화번호 검색은 숫자만 사용
        String phoneQuery = keyword.matches("[0-9()+\\s-]+")
                ? keyword.replaceAll("[^0-9]", "") : "";

        // count와 목록 조회를 동일한 읽기 트랜잭션으로 처리
        long totalCount = customerMapper.count(keyword, phoneQuery);
        long offset = (page - 1L) * Page.SIZE;

        // 범위를 벗어나도 실제 전체 건수와 페이지 수 유지
        List<CustomerSummary> items = offset >= totalCount
                ? List.of()
                : customerMapper.findPage(keyword, phoneQuery, Page.SIZE, offset);

        return Page.of(items, page, totalCount);
    }

    // 고객 ID로 상세 조회
    public CustomerDetail getCustomer(Long id) {
        var customer = customerMapper.findById(id);

        if (customer == null) {
            throw new ApiException(404, "NOT_FOUND", "고객이 없습니다.");
        }

        return customer;
    }

    // 신규 고객 등록
    @Transactional
    public CustomerDetail createCustomer(CustomerRequest request) {
        String phone = normalizePhone(request.phone());
        String notes = normalizeNotes(request.notes());

        try {
            customerMapper.insert(request.name().strip(), phone, notes);
        } catch (DuplicateKeyException e) {
            // UNIQUE 제약조건 위반 시 예외 발생 및 롤백
            throw new ApiException(409, "DUPLICATE_PHONE", "이미 등록된 전화번호입니다.");
        }

        // 전화번호로 등록된 고객 정보와 자동 생성된 ID 조회
        return customerMapper.findByPhone(phone);
    } // 정상 종료 시 커밋

    // 기존 고객 정보 수정
    @Transactional
    public CustomerDetail updateCustomer(Long id, CustomerRequest request) {
        String phone = normalizePhone(request.phone());
        String notes = normalizeNotes(request.notes());

        try {
            customerMapper.update(id, request.name().strip(), phone, notes);
        } catch (DuplicateKeyException e) {
            // 다른 고객의 전화번호와 중복 시 롤백
            throw new ApiException(409, "DUPLICATE_PHONE", "이미 등록된 전화번호입니다.");
        }

        // 수정 결과 조회, 존재하지 않는 ID는 404 반환
        return getCustomer(id);
    } // 정상 종료 시 커밋

    // 전화번호 형식 검증 및 숫자로 정규화
    private String normalizePhone(String phone) {
        String value = phone.strip();

        // 숫자 및 일반 전화번호 형식 문자만 허용
        if (!value.matches("[0-9()+\\s-]+")) {
            throw new ApiException(400, "INVALID_INPUT", "전화번호 형식을 확인해 주세요.");
        }

        String normalized = value.replaceAll("[^0-9]", "");

        // 국내 휴대전화 및 일반전화 번호 형식 검증
        if (!normalized.matches(
                "010[0-9]{8}|02[0-9]{7,8}|0(?:31|32|33|41|42|43|44|51|52|53|54|55|61|62|63|64)[0-9]{7,8}")) {
            throw new ApiException(400, "INVALID_INPUT",
                    "전화번호 형식을 확인해 주세요.");
        }

        return normalized;
    }

    // 빈 특이사항은 null로 저장, TEXT 컬럼의 최대 바이트 수 검증
    private String normalizeNotes(String notes) {
        if (notes == null || notes.isBlank()) {
            return null;
        }

        String value = notes.strip();
        if (value.getBytes(StandardCharsets.UTF_8).length > 65535) {
            throw new ApiException(400, "INVALID_INPUT", "특이사항이 너무 깁니다.");
        }

        return value;
    }
}