package com.nailshop.controller;

import com.nailshop.dto.settings.Assignee;
import com.nailshop.dto.settings.UserAccount;
import com.nailshop.dto.settings.UserRequest;
import com.nailshop.service.SettingsService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.nailshop.domain.ServiceItem;
import com.nailshop.domain.MembershipProduct;
import com.nailshop.dto.settings.ServiceRequest;
import com.nailshop.dto.settings.MembershipProductRequest;

// 환경 설정 관련 API 요청 처리
@RestController
@RequestMapping("/api")
public class SettingsController {

    private final SettingsService settingsService;

    public SettingsController(SettingsService settingsService) {
        this.settingsService = settingsService;
    }

    // 예약 담당자 목록 조회 (관리자 및 직원)
    @GetMapping("/users/assignees")
    public List<Assignee> assignees() {
        return settingsService.getAssignees();
    }

    // 전체 사용자 계정 목록 조회 (관리자)
    @GetMapping("/users")
    public List<UserAccount> users() {
        return settingsService.getUsers();
    }

    // 신규 사용자 계정 등록 및 201 응답 반환 (관리자)
    @PostMapping("/users")
    public ResponseEntity<UserAccount> createUser(
            @Valid @RequestBody UserRequest request) {
        return ResponseEntity.status(201)
                .body(settingsService.createUser(request));
    }

    // 사용자 ID를 기준으로 계정 정보 및 권한 수정 (관리자)
    @PutMapping("/users/{user_id}")
    public UserAccount updateUser(
            @PathVariable("user_id") Long id,
            @Valid @RequestBody UserRequest request) {
        return settingsService.updateUser(id, request);
    }
    
    @GetMapping("/services")
    public List<ServiceItem> services() {
        return settingsService.getServices();
    }

    @PostMapping("/services")
    public ResponseEntity<ServiceItem> createService(
            @Valid @RequestBody ServiceRequest request) {
        return ResponseEntity.status(201)
                .body(settingsService.createService(request));
    }

    @PutMapping("/services/{service_id}")
    public ServiceItem updateService(
            @PathVariable("service_id") Long id,
            @Valid @RequestBody ServiceRequest request) {
        return settingsService.updateService(id, request);
    }

    @GetMapping("/membership-products")
    public List<MembershipProduct> membershipProducts() {
        return settingsService.getMembershipProducts();
    }

    @PostMapping("/membership-products")
    public ResponseEntity<MembershipProduct> createMembershipProduct(
            @Valid @RequestBody MembershipProductRequest request) {
        return ResponseEntity.status(201)
                .body(settingsService.createMembershipProduct(request));
    }

    @PutMapping("/membership-products/{product_id}")
    public MembershipProduct updateMembershipProduct(
            @PathVariable("product_id") Long id,
            @Valid @RequestBody MembershipProductRequest request) {
        return settingsService.updateMembershipProduct(id, request);
    }
}