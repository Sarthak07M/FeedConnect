package com.feedconnect.backend.config;

import com.feedconnect.backend.exception.ApiAccessDeniedHandler;
import com.feedconnect.backend.exception.ApiAuthenticationEntryPoint;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfiguration {

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	AuthenticationManager authenticationManager(
			UserDetailsService userDetailsService,
			PasswordEncoder passwordEncoder) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
		provider.setPasswordEncoder(passwordEncoder);
		return new ProviderManager(provider);
	}

	@Bean
	SecurityFilterChain securityFilterChain(
			HttpSecurity http,
			@Qualifier("accessJwtDecoder") JwtDecoder accessJwtDecoder,
			ApiAuthenticationEntryPoint authenticationEntryPoint,
			ApiAccessDeniedHandler accessDeniedHandler) throws Exception {
		return http
				.csrf(AbstractHttpConfigurer::disable)
				.cors(Customizer.withDefaults())
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.formLogin(AbstractHttpConfigurer::disable)
				.httpBasic(AbstractHttpConfigurer::disable)
				.logout(AbstractHttpConfigurer::disable)
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint(authenticationEntryPoint)
						.accessDeniedHandler(accessDeniedHandler))
				.authorizeHttpRequests(authorize -> authorize
						.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
						.requestMatchers("/api/v1/health", "/actuator/health", "/actuator/health/**").permitAll()
						.requestMatchers(HttpMethod.POST,
								"/api/v1/auth/register",
								"/api/v1/auth/login",
								"/api/v1/auth/refresh",
								"/api/v1/auth/logout").permitAll()
						.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
						.requestMatchers(HttpMethod.GET, "/api/v1/users/me").authenticated()
						.requestMatchers(HttpMethod.GET, "/api/v1/users/me/profile").authenticated()
						.requestMatchers(HttpMethod.PUT, "/api/v1/users/me/profile").authenticated()
						.requestMatchers(HttpMethod.GET,
								"/api/v1/notifications",
								"/api/v1/notifications/unread-count").authenticated()
						.requestMatchers(HttpMethod.PATCH, "/api/v1/notifications/*/read").authenticated()
						.requestMatchers(HttpMethod.GET,
								"/api/v1/recipients/me/requirements",
								"/api/v1/recipients/me/requests",
								"/api/v1/food-listings/discover").hasAnyRole("ANIMAL_NGO", "INDIVIDUAL_FEEDER")
						.requestMatchers(HttpMethod.GET, "/api/v1/food-listings/*/matches")
								.hasRole("FOOD_PROVIDER")
						.requestMatchers(HttpMethod.PUT, "/api/v1/recipients/me/requirements")
								.hasAnyRole("ANIMAL_NGO", "INDIVIDUAL_FEEDER")
						.requestMatchers(HttpMethod.POST, "/api/v1/food-listings/*/requests")
								.hasAnyRole("ANIMAL_NGO", "INDIVIDUAL_FEEDER")
						.requestMatchers(HttpMethod.GET, "/api/v1/providers/me/requests")
								.hasRole("FOOD_PROVIDER")
						.requestMatchers(HttpMethod.POST,
								"/api/v1/food-requests/*/accept",
								"/api/v1/food-requests/*/reject").hasRole("FOOD_PROVIDER")
						.requestMatchers(HttpMethod.POST, "/api/v1/food-requests/*/cancel")
								.hasAnyRole("ANIMAL_NGO", "INDIVIDUAL_FEEDER")
						.requestMatchers(HttpMethod.GET,
								"/api/v1/delivery-partners/me/availability",
								"/api/v1/delivery-partners/me/assignments",
								"/api/v1/delivery-partners/me/assignments/available")
								.hasRole("DELIVERY_PARTNER")
						.requestMatchers(HttpMethod.PUT, "/api/v1/delivery-partners/me/availability")
								.hasRole("DELIVERY_PARTNER")
						.requestMatchers(HttpMethod.POST,
								"/api/v1/delivery-assignments/*/accept",
								"/api/v1/delivery-assignments/*/reject",
								"/api/v1/delivery-assignments/*/fail")
								.hasRole("DELIVERY_PARTNER")
						.requestMatchers(HttpMethod.POST,
								"/api/v1/delivery-assignments/*/pickup",
								"/api/v1/delivery-assignments/*/delivery")
								.hasRole("DELIVERY_PARTNER")
						.requestMatchers(HttpMethod.POST, "/api/v1/delivery-assignments/*/pickup-otp")
								.hasRole("FOOD_PROVIDER")
						.requestMatchers(HttpMethod.POST,
								"/api/v1/delivery-assignments/*/delivery-otp",
								"/api/v1/delivery-assignments/*/utilization")
								.hasAnyRole("ANIMAL_NGO", "INDIVIDUAL_FEEDER")
						.requestMatchers(HttpMethod.GET, "/api/v1/admin/delivery-assignments")
								.hasRole("ADMIN")
						.requestMatchers(HttpMethod.POST, "/api/v1/admin/delivery-assignments/*/reassign")
								.hasRole("ADMIN")
						.requestMatchers(HttpMethod.GET, "/api/v1/food-listings/mine").hasRole("FOOD_PROVIDER")
						.requestMatchers(HttpMethod.GET, "/api/v1/food-listings/**").authenticated()
						.requestMatchers(HttpMethod.POST, "/api/v1/food-listings/**").hasRole("FOOD_PROVIDER")
						.requestMatchers(HttpMethod.PUT, "/api/v1/food-listings/**").hasRole("FOOD_PROVIDER")
						.anyRequest().denyAll())
				.oauth2ResourceServer(resourceServer -> resourceServer
						.authenticationEntryPoint(authenticationEntryPoint)
						.accessDeniedHandler(accessDeniedHandler)
						.jwt(jwt -> jwt
								.decoder(accessJwtDecoder)
								.jwtAuthenticationConverter(jwtAuthenticationConverter())))
				.build();
	}

	@Bean
	JwtAuthenticationConverter jwtAuthenticationConverter() {
		JwtGrantedAuthoritiesConverter authoritiesConverter = new JwtGrantedAuthoritiesConverter();
		authoritiesConverter.setAuthoritiesClaimName("role");
		authoritiesConverter.setAuthorityPrefix("ROLE_");

		JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
		converter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);
		return converter;
	}
}
