package com.nailshop.config;

import com.nailshop.mapper.UserMapper;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@Profile("!test")
public class InitialAdminConfig {

    @Bean
    ApplicationRunner initialAdmin(UserMapper userMapper,
            PasswordEncoder passwordEncoder, Environment env) {
        return args -> {
            // 최초 실행에서 계정이 없을 때만 관리자 등록
            if (userMapper.count() > 0) {
                return;
            }

            String username = env.getRequiredProperty("APP_ADMIN_USERNAME");
            String password = env.getRequiredProperty("APP_ADMIN_PASSWORD");
            String name = env.getRequiredProperty("APP_ADMIN_NAME");

            // BCrypt 입력 길이 제한은 UTF-8 바이트 기준
            if (username.isBlank() || username.length() > 50
                    || name.isBlank() || name.length() > 50
                    || password.isBlank()
                    || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw new IllegalStateException("초기 관리자 설정값 확인 필요");
            }

            userMapper.insert(username, passwordEncoder.encode(password),
                    name, "ADMIN");
        };
    }
}