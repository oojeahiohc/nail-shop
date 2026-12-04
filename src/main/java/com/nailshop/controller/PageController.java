package com.nailshop.controller;

import com.nailshop.mapper.EnvironmentMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@Profile({"local", "test"}) // 로컬 및 테스트 환경에서만 제공
public class PageController {

    private final EnvironmentMapper environmentMapper;

    public PageController(EnvironmentMapper environmentMapper) {
        this.environmentMapper = environmentMapper;
    }

    // 연결 확인용 임시 화면, 업무 화면 구현 시 교체
    @GetMapping("/")
    public String index(Model model) {
        // 실제 DB 조회 결과를 Thymeleaf 화면에 전달
        model.addAttribute("databaseName", environmentMapper.databaseName());
        return "environment";
    }
}