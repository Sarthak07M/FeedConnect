package com.feedconnect.backend.config;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class WebConfigurationTest {

	@Test
	void allowsOnlyTheConfiguredDevelopmentOriginForApiRequests() {
		TestCorsRegistry registry = new TestCorsRegistry();
		new WebConfiguration("http://localhost:5173").addCorsMappings(registry);

		CorsConfiguration cors = registry.mappings().get("/api/**");

		assertNotNull(cors);
		assertEquals(List.of("http://localhost:5173"), cors.getAllowedOrigins());
		assertEquals(List.of("GET", "POST", "PUT", "PATCH", "OPTIONS"), cors.getAllowedMethods());
	}

	private static class TestCorsRegistry extends CorsRegistry {

		Map<String, CorsConfiguration> mappings() {
			return getCorsConfigurations();
		}
	}
}
