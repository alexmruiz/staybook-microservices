package com.hotelsbook.reviews.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotelsbook.reviews.controller.ReviewController;
import com.hotelsbook.reviews.dto.request.ReviewRequestDto;
import com.hotelsbook.reviews.dto.response.ReviewResponseDto;
import com.hotelsbook.reviews.dto.response.ReviewSummaryResponseDto;
import com.hotelsbook.reviews.service.ReviewService;

@WebMvcTest(
        controllers = ReviewController.class,
        properties = {
                "spring.config.name=controller-test",
                "spring.config.import=optional:configserver:",
                "jwt.secret=test-secret-key-for-controller-tests"
        })
@Import(SecurityConfig.class)
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ReviewService reviewService;

    @Test
    void jwtAuthenticationConverter_whenRoleClaimIsAdmin_grantsRoleAdminAuthority() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .claim("role", "ROLE_ADMIN")
                .build();
        JwtAuthenticationConverter converter = new SecurityConfig().jwtAuthenticationConverter();

        assertThat(converter.convert(jwt).getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN");
    }

    @Test
    void protectedGet_withoutAuthentication_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/reviews"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(reviewService);
    }

    @Test
    void hotelSummary_withoutAuthentication_isPublic() throws Exception {
        when(reviewService.getAverageQualification(5L))
                .thenReturn(new ReviewSummaryResponseDto(List.of(), null));

        mockMvc.perform(get("/api/reviews/hotel/{hotelId}/summary", 5))
                .andExpect(status().isOk());

        verify(reviewService).getAverageQualification(5L);
    }

    @Test
    void update_withNonAdminAuthority_returnsForbidden() throws Exception {
        mockMvc.perform(put("/api/reviews/{id}", "1")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ReviewRequestDto(5L, 4.0, "review"))))
                .andExpect(status().isForbidden());

        verifyNoInteractions(reviewService);
    }

    @Test
    void update_withAdminAuthority_reachesController() throws Exception {
        ReviewResponseDto response = new ReviewResponseDto("1", 5L, 7L, 4.0, "review", Instant.now());
        ReviewRequestDto request = new ReviewRequestDto(5L, 4.0, "review");
        when(reviewService.update(eq("1"), any(ReviewRequestDto.class))).thenReturn(response);

        mockMvc.perform(put("/api/reviews/{id}", "1")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        verify(reviewService).update(eq("1"), any(ReviewRequestDto.class));
    }
}
