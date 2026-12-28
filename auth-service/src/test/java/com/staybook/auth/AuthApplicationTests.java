package com.staybook.auth;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import com.staybook.auth.config.TestBeansConfig;
import com.staybook.auth.config.TestCacheConfig;

@SpringBootTest
@Import({ TestBeansConfig.class, TestCacheConfig.class })
@ActiveProfiles("test")
class AuthApplicationTests {

	@Test
	void contextLoads() {
	}

}
