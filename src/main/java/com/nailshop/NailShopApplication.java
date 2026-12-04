package com.nailshop;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class NailShopApplication {

    public static void main(String[] args) {
        // JVM 기본 시간대를 한국 시간으로 고정
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
        SpringApplication.run(NailShopApplication.class, args);
    }
}