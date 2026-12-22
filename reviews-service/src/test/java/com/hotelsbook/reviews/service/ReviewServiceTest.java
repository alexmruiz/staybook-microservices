package com.hotelsbook.reviews.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.hotelsbook.reviews.dto.request.ReviewRequestDto;
import com.hotelsbook.reviews.dto.response.ReviewResponseDto;
import com.hotelsbook.reviews.dto.response.ReviewSummaryResponseDto;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.hotelsbook.reviews.entity.ReviewEntity;
import com.hotelsbook.reviews.exception.ReviewCreatedException;
import com.hotelsbook.reviews.exception.ReviewNotFoundException;
import com.hotelsbook.reviews.mapper.ReviewMapper;
import com.hotelsbook.reviews.repository.ReviewRepository;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock
    private ReviewRepository repository;

    @Mock
    private ReviewMapper mapper;

    @InjectMocks
    private ReviewService service;

    private ReviewEntity review;
    private ReviewRequestDto request;
    private ReviewResponseDto response;

    @BeforeEach
    void setUp() {
        review = new ReviewEntity(3L, 4.00);
        request = new ReviewRequestDto( 3L, 4.00, "ss");
        response = new ReviewResponseDto("2", 1L, 3L, 4.00, "test", Instant.now());
    }

    @Test
    void create_ShouldReturnReviewResponseDto() {
        Long userId = 5L;
        when(repository.existsByHotelIdAndUserId(request.hotelId(), userId)).thenReturn(false);

        when(mapper.toEntity(request)).thenReturn(review);
        when(repository.save(review)).thenReturn(review);
        when(mapper.toResponseDto(review)).thenReturn(response);

        ReviewResponseDto result = service.create(userId, request);

        assertNotNull(result);
        assertEquals("2", result.id());
        assertEquals(4.00, result.qualification());
        assertEquals(request.description(), review.getDescription());

        verify(repository).existsByHotelIdAndUserId(request.hotelId(), userId);
        verify(mapper).toEntity(request);
        verify(repository).save(review);
        verify(mapper).toResponseDto(review);
    }

    @Test
    void create_WhenReviewAlreadyExists_ShouldThrowExceptionWithoutSaving() {
        Long userId = 5L;
        when(repository.existsByHotelIdAndUserId(request.hotelId(), userId)).thenReturn(true);

        ReviewCreatedException exception = assertThrows(
                ReviewCreatedException.class,
                () -> service.create(userId, request));

        assertEquals("Ya se ha creado una reseña de este hotel", exception.getMessage());
        verify(repository).existsByHotelIdAndUserId(request.hotelId(), userId);
        verify(mapper, never()).toEntity(any());
        verify(repository, never()).save(any());
    }

    @Test
    void findAll_ShouldReturnMappedPage() {
        Pageable pageable = PageRequest.of(1, 2);
        Page<ReviewEntity> reviewPage = new PageImpl<>(List.of(review), pageable, 5);
        when(repository.findAll(pageable)).thenReturn(reviewPage);
        when(mapper.toResponseDto(review)).thenReturn(response);

        Page<ReviewResponseDto> result = service.findAll(pageable);

        assertNotNull(result);
        assertEquals(List.of(response), result.getContent());
        assertEquals(1, result.getNumber());
        assertEquals(2, result.getSize());
        assertEquals(5, result.getTotalElements());
        assertEquals(3, result.getTotalPages());

        verify(repository).findAll(pageable);
        verify(mapper).toResponseDto(review);
    }

    @Test
    void findById_WhenIdExists_ShouldReturnReview() {
        when(repository.findById("1")).thenReturn(Optional.of(review));
        when(mapper.toResponseDto(review)).thenReturn(response);

        ReviewResponseDto result = service.findById("1");

        assertNotNull(result);
        assertEquals("2", result.id());
        assertEquals(4.00, result.qualification());

        verify(repository).findById("1");
        verify(mapper).toResponseDto(review);
    }

    @Test
    void findById_WhenIdDoesNotExist_ShouldThrowException() {
        String id = "99";

        when(repository.findById(id)).thenReturn(Optional.empty());

        ReviewNotFoundException exception = assertThrows(ReviewNotFoundException.class, () -> service.findById(id));

        assertEquals("Reseña no encontrada con Id: " + id, exception.getMessage());

        verify(repository).findById(id);
        verify(mapper, never()).toResponseDto(any());
    }

    @Test
    void update_WhenIdExists_ShouldUpdateAndReturnResponse() {
        String id = "1";
        ReviewRequestDto requestUpdate = new ReviewRequestDto(2L, 4.00, "ss");

        when(repository.findById(id)).thenReturn(Optional.of(review));
        when(repository.save(any())).thenAnswer(inv -> {
            ReviewEntity saved = inv.getArgument(0);
            saved.setId("1");
            return saved;
        });
        when(mapper.toResponseDto(any())).thenAnswer(inv -> {
            ReviewEntity e = inv.getArgument(0);
            return new ReviewResponseDto(e.getId(), e.getHotelId(), e.getUserId(), e.getQualification(), "test", response.createdAt());
        });

        ReviewResponseDto result = service.update(id, requestUpdate);

        assertNotNull(result);
        assertEquals(2L, result.hotelId());
        assertEquals(requestUpdate.description(), review.getDescription());

        verify(repository).findById(id);
        verify(repository).save(review);
        verify(mapper).toResponseDto(review);
    }

    @Test
    void update_WhenIdDoesNotExist_ShouldThrowException() {
        String id = "88";
        when(repository.findById(id)).thenReturn(Optional.empty());

        ReviewNotFoundException exception = assertThrows(
                ReviewNotFoundException.class,
                () -> service.update(id, request));

        assertEquals("Reseña no encontrada", exception.getMessage());
        verify(repository).findById(id);
        verify(repository, never()).save(any());
    }

    @Test
    void delete_WhenIdExists_ShouldDeleteSuccessfully() {
        String id = "1";
        when(repository.existsById(id)).thenReturn(true);
        doNothing().when(repository).deleteById(id);

        assertDoesNotThrow(() -> service.delete(id));

        verify(repository).existsById(id);
        verify(repository).deleteById(id);
    }

    @Test
    void delete_WhenIdDoesNotExist_ShouldThrowException() {
        String id = "99";
        when(repository.existsById(id)).thenReturn(false);

        ReviewNotFoundException exception = assertThrows(
                ReviewNotFoundException.class,
                () -> service.delete(id));

        assertEquals("No se encontró la reseña con id: " + id, exception.getMessage());
        verify(repository).existsById(id);
        verify(repository, never()).deleteById(any());
    }

    @Test
    void findByHotelId_WhenExists_ReturnsList() {
        Long hotelId = 1L;
        when(repository.findByHotelId(hotelId)).thenReturn(List.of(review));
        when(mapper.toResponseDto(review)).thenReturn(response);

        List<ReviewResponseDto> result = service.findByHotelId(hotelId);

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(hotelId, result.get(0).hotelId());

        verify(repository).findByHotelId(hotelId);
        verify(mapper).toResponseDto(review);
    }

    @Test
    void findByHotelId_WhenNoReviews_ReturnsEmptyList() {
        Long hotelId = 99L;
        when(repository.findByHotelId(hotelId)).thenReturn(List.of());

        List<ReviewResponseDto> result = service.findByHotelId(hotelId);

        assertNotNull(result);
        assertTrue(result.isEmpty());

        verify(repository).findByHotelId(hotelId);
        verify(mapper, never()).toResponseDto(any());
    }

    @Test
    void getAverageQualification_WhenReviewsExist_ReturnsReviewsAndAverage() {
        Long hotelId = 1L;
        ReviewEntity secondReview = new ReviewEntity(hotelId, 2.00);
        ReviewResponseDto secondResponse = new ReviewResponseDto(
                "3", hotelId, 4L, 2.00, "segunda reseña", response.createdAt());
        when(repository.findByHotelId(hotelId)).thenReturn(List.of(review, secondReview));
        when(mapper.toResponseDto(review)).thenReturn(response);
        when(mapper.toResponseDto(secondReview)).thenReturn(secondResponse);

        ReviewSummaryResponseDto result = service.getAverageQualification(hotelId);

        assertNotNull(result);
        assertEquals(List.of(response, secondResponse), result.reviews());
        assertEquals(Double.valueOf(3.00), result.averageQualification());

        verify(repository).findByHotelId(hotelId);
        verify(mapper).toResponseDto(review);
        verify(mapper).toResponseDto(secondReview);
    }

    @Test
    void getAverageQualification_WhenNoReviews_ReturnsZeroAverage() {
        Long hotelId = 99L;
        when(repository.findByHotelId(hotelId)).thenReturn(List.of());

        ReviewSummaryResponseDto result = service.getAverageQualification(hotelId);

        assertNotNull(result);
        assertTrue(result.reviews().isEmpty());
        assertEquals(Double.valueOf(0.00), result.averageQualification());

        verify(repository).findByHotelId(hotelId);
        verify(mapper, never()).toResponseDto(any());
    }

    @Test
    void getAverageQualification_WhenRepositoryFails_PropagatesException() {
        Long hotelId = 1L;
        IllegalStateException repositoryException = new IllegalStateException("Error consultando las reseñas");
        when(repository.findByHotelId(hotelId)).thenThrow(repositoryException);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.getAverageQualification(hotelId));

        assertEquals(repositoryException.getMessage(), exception.getMessage());
        verify(repository).findByHotelId(hotelId);
        verify(mapper, never()).toResponseDto(any());
    }

}
