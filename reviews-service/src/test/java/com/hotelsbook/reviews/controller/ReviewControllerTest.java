package com.hotelsbook.reviews.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotelsbook.reviews.config.PaginationConfig;
import com.hotelsbook.reviews.dto.request.ReviewRequestDto;
import com.hotelsbook.reviews.dto.response.ReviewResponseDto;
import com.hotelsbook.reviews.dto.response.ReviewSummaryResponseDto;
import com.hotelsbook.reviews.exception.ReviewNotFoundException;
import com.hotelsbook.reviews.service.ReviewService;

@WebMvcTest(
        controllers = ReviewController.class,
        properties = {
                "spring.config.name=controller-test",
                "spring.config.import=optional:configserver:",
                "jwt.secret=test-secret-key-for-controller-tests"
        })
@Import(PaginationConfig.class)
class ReviewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ReviewService reviewService;

    private ReviewRequestDto requestDto;
    private ReviewResponseDto responseDto;

    @BeforeEach
    void setUp() {
        requestDto = new ReviewRequestDto(5L, 4.00, "ss");
        responseDto = new ReviewResponseDto("1", 5L, 5L, 4.00, "test", Instant.now());
    }

    @Nested
    @DisplayName("POST /api/reviews")
    class CreateTests {

        @Test
        @DisplayName("Debe retornar HTTP 201 Created y el objeto creado")
        void create_ShouldReturnStatus201() throws Exception {
            when(reviewService.create(any(Long.class), any(ReviewRequestDto.class))).thenReturn(responseDto);

            mockMvc.perform(post("/api/reviews")
                    .with(jwt().jwt(jwt -> jwt.claim("userId", 5L)))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(requestDto)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.qualification").value(4))
                    .andExpect(jsonPath("$.hotelId").value(5));

            verify(reviewService).create(eq(5L), any(ReviewRequestDto.class));
        }

        @Test
        @DisplayName("Debe retornar HTTP 401 si el JWT no tiene un userId numérico")
        void create_WhenJwtHasNoNumericUserId_ShouldReturnStatus401() throws Exception {
            mockMvc.perform(post("/api/reviews")
                    .with(jwt())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(requestDto)))
                    .andExpect(status().isUnauthorized());

            verifyNoInteractions(reviewService);
        }
    }

    @Nested
    @DisplayName("GET /api/reviews")
    class FindAllTests {

        @Test
        @DisplayName("Debe retornar HTTP 200 OK con una página de reseñas")
        void findAll_ShouldReturnStatus200AndPage() throws Exception {
            Pageable pageable = PageRequest.of(0, 10);
            Page<ReviewResponseDto> page = new PageImpl<>(List.of(responseDto), pageable, 1);
            when(reviewService.findAll(any(Pageable.class))).thenReturn(page);

            mockMvc.perform(get("/api/reviews")
                    .param("page", "0")
                    .param("size", "10")
                    .with(jwt()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content.length()").value(1))
                    .andExpect(jsonPath("$.content[0].id").value("1"))
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.number").value(0))
                    .andExpect(jsonPath("$.size").value(10));

            verify(reviewService).findAll(any(Pageable.class));
        }

        @Test
        @DisplayName("Debe aplicar los valores por defecto de paginación y orden")
        void findAll_WithoutPagingParameters_ShouldUseDefaults() throws Exception {
            Pageable expectedPageable = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "createdAt"));
            when(reviewService.findAll(any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(responseDto), expectedPageable, 1));

            mockMvc.perform(get("/api/reviews").with(jwt()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.size").value(20))
                    .andExpect(jsonPath("$.number").value(0));

            ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
            verify(reviewService).findAll(pageableCaptor.capture());
            assertThat(pageableCaptor.getValue()).isEqualTo(expectedPageable);
        }

        @Test
        @DisplayName("Debe limitar a 100 el tamaño de página solicitado")
        void findAll_WhenRequestedPageSizeExceedsMaximum_ShouldCapPageSize() throws Exception {
            Pageable cappedPageable = PageRequest.of(0, 100, Sort.by(Sort.Direction.DESC, "createdAt"));
            when(reviewService.findAll(any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(responseDto), cappedPageable, 1));

            mockMvc.perform(get("/api/reviews")
                    .param("size", "101")
                    .with(jwt()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.size").value(100));

            ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
            verify(reviewService).findAll(pageableCaptor.capture());
            assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(100);
        }
    }

    @Nested
    @DisplayName("GET /api/reviews/hotels")
    class FindByHotelTests {

        @Test
        @DisplayName("Debe retornar HTTP 200 OK con la lista de reseñas para un hotel")
        void findByHotelId_WhenExists_ShouldReturnList() throws Exception {
            when(reviewService.findByHotelId(5L)).thenReturn(List.of(responseDto));

            mockMvc.perform(get("/api/reviews/hotel/{hotelId}", 5).with(jwt()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.size()").value(1))
                    .andExpect(jsonPath("$[0].hotelId").value(5));

            verify(reviewService).findByHotelId(5L);
        }

        @Test
        @DisplayName("Debe retornar HTTP 200 OK y lista vacía si no hay reseñas")
        void findByHotelId_WhenNoReviews_ReturnsEmpty() throws Exception {
            when(reviewService.findByHotelId(99L)).thenReturn(List.of());

            mockMvc.perform(get("/api/reviews/hotel/{hotelId}", 99).with(jwt()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.size()").value(0));

            verify(reviewService).findByHotelId(99L);
        }

    }

    @Nested
    @DisplayName("GET /api/reviews/hotel/{hotelId}/summary")
    class AverageQualificationTests {

        @Test
        @DisplayName("Debe retornar las reseñas del hotel y su calificación media")
        void getAverageQualification_ShouldReturnSummary() throws Exception {
            ReviewSummaryResponseDto summary = new ReviewSummaryResponseDto(List.of(responseDto), 4.00);
            when(reviewService.getAverageQualification(5L)).thenReturn(summary);

            mockMvc.perform(get("/api/reviews/hotel/{hotelId}/summary", 5).with(jwt()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.reviews.size()").value(1))
                    .andExpect(jsonPath("$.reviews[0].id").value("1"))
                    .andExpect(jsonPath("$.reviews[0].hotelId").value(5))
                    .andExpect(jsonPath("$.averageQualification").value(4.00));

            verify(reviewService).getAverageQualification(5L);
        }
    }

    @Nested
    @DisplayName("GET /api/reviews/{id}")
    class FindByIdTests {

        @Test
        @DisplayName("Debe retornar HTTP 200 OK cuando la reseña existe")
        void findById_WhenExists_ShouldReturnStatus200() throws Exception {
            when(reviewService.findById("1")).thenReturn(responseDto);

            mockMvc.perform(get("/api/reviews/{id}", "1").with(jwt()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value("1"));

            verify(reviewService).findById("1");
        }

        @Test
        @DisplayName("Debe retornar HTTP 404 Not Found si la reseña no existe")
        void findById_WhenDoesNotExist_ShouldReturnStatus404() throws Exception {
            when(reviewService.findById("99")).thenThrow(new ReviewNotFoundException("Reseña no encontrada"));

            mockMvc.perform(get("/api/reviews/{id}", "99").with(jwt()))
                    .andExpect(status().isNotFound());

            verify(reviewService).findById("99");
        }
    }

    @Nested
    @DisplayName("PUT /api/reviews/{id}")
    class UpdateTests {

        @Test
        @DisplayName("Debe retornar HTTP 200 OK al actualizar una reseña")
        void update_WhenExists_ShouldReturnStatus200() throws Exception {
            when(reviewService.update(eq("1"), any(ReviewRequestDto.class))).thenReturn(responseDto);

            mockMvc.perform(put("/api/reviews/{id}", "1")
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(requestDto)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value("1"));

            verify(reviewService).update(eq("1"), any(ReviewRequestDto.class));
        }
    }

    @Nested
    @DisplayName("DELETE /api/reviews/{id}")
    class DeleteTests {

        @Test
        @DisplayName("Debe retornar HTTP 204 No Content al eliminar")
        void delete_WhenExists_ShouldReturnStatus204() throws Exception {
            String id = "1";
            doNothing().when(reviewService).delete(id);

            mockMvc.perform(delete("/api/reviews/{id}", id)
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                    .andExpect(status().isNoContent());

            verify(reviewService).delete(id);
        }

        @Test
        @DisplayName("Debe retornar HTTP 404 Not Found al intentar eliminar un id inexistente")
        void delete_WhenDoesNotExist_ShouldReturnStatus404() throws Exception {
            String id = "99";
            doThrow(new ReviewNotFoundException("No se encontró la reseña")).when(reviewService).delete(id);

            mockMvc.perform(delete("/api/reviews/{id}", id)
                    .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                    .andExpect(status().isNotFound());

            verify(reviewService).delete(id);
        }
    }
}