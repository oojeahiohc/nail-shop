package com.nailshop.controller;

import com.nailshop.dto.common.Page;
import com.nailshop.dto.customer.CustomerDetail;
import com.nailshop.dto.customer.CustomerRequest;
import com.nailshop.dto.customer.CustomerSummary;
import com.nailshop.service.CustomerService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    // 고객 목록 및 검색 (기본 1페이지)
    @GetMapping
    public Page<CustomerSummary> customers(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "page", defaultValue = "1") int page) {
        return customerService.getCustomers(q, page);
    }

    // 신규 고객 등록 (201)
    @PostMapping
    public ResponseEntity<CustomerDetail> createCustomer(
            @Valid @RequestBody CustomerRequest request) {
        return ResponseEntity.status(201)
                .body(customerService.createCustomer(request));
    }

    // 고객 상세 조회
    @GetMapping("/{customer_id}")
    public CustomerDetail customer(@PathVariable("customer_id") Long id) {
        return customerService.getCustomer(id);
    }

    // 고객 정보 수정
    @PutMapping("/{customer_id}")
    public CustomerDetail updateCustomer(
            @PathVariable("customer_id") Long id,
            @Valid @RequestBody CustomerRequest request) {
        return customerService.updateCustomer(id, request);
    }
}