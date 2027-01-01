package com.coreflows.moderation.api;

import com.coreflows.moderation.api.security.WebSecurityProperties;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/** Điểm khởi động riêng cho test slice của module api (module api không có @SpringBootApplication). */
@SpringBootApplication
@EnableConfigurationProperties(WebSecurityProperties.class)
public class ApiTestApplication {
}
