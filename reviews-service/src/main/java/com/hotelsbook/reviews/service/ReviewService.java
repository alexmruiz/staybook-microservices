package com.hotelsbook.reviews.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import com.hotelsbook.reviews.dto.request.ReviewRequestDto;
import com.hotelsbook.reviews.dto.response.ReviewResponseDto;
import com.hotelsbook.reviews.dto.response.ReviewSummaryResponseDto;
import com.hotelsbook.reviews.entity.ReviewEntity;
import com.hotelsbook.reviews.exception.ReviewCreatedException;
import com.hotelsbook.reviews.exception.ReviewNotFoundException;
import com.hotelsbook.reviews.mapper.ReviewMapper;
import com.hotelsbook.reviews.repository.ReviewRepository;

@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;

    private final ReviewMapper reviewMapper;

    public ReviewService(ReviewRepository reviewRepository, ReviewMapper reviewMapper) {
        this.reviewRepository = reviewRepository;
        this.reviewMapper = reviewMapper;
    }

    /**
     * Create
     * 
     * @param request ReviewRequestDto
     * @return ReviewResponseDto
     */
    public ReviewResponseDto create(Long userId, ReviewRequestDto request) {

        if (reviewRepository.existsByHotelIdAndUserId(request.hotelId(), userId)) {
            throw new ReviewCreatedException("Ya se ha creado una reseña de este hotel");
        }

        ReviewEntity reviewEntity = reviewMapper.toEntity(request);

        if (request.description() != null) {
            reviewEntity.setDescription(request.description());
        }

        reviewEntity.setUserId(userId);

        ReviewEntity saved = reviewRepository.save(reviewEntity);
        return reviewMapper.toResponseDto(saved);
    }

    /**
     * Find all
     * @param pageable
     * @return ReviewResponseDto
     */
    public Page<ReviewResponseDto> findAll(Pageable pageable) {
        return reviewRepository.findAll(pageable).map(reviewMapper::toResponseDto);
    }

    /**
     * find by id
     * 
     * @param id
     * @return
     */
    public ReviewResponseDto findById(String id) {
        ReviewEntity review = reviewRepository.findById(id)
                .orElseThrow(() -> new ReviewNotFoundException("Reseña no encontrada con Id: " + id));

        return reviewMapper.toResponseDto(review);
    }

    /**
     * Update a review
     * 
     * @param Long             id
     * @param ReviewRequestDto request
     * @return ReviewResponseDto
     */
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ReviewResponseDto update(String id, ReviewRequestDto request) {
        ReviewEntity existReview = reviewRepository.findById(id)
                .orElseThrow(() -> new ReviewNotFoundException("Reseña no encontrada"));

        existReview.setQualification(request.qualification());
        existReview.setHotelId(request.hotelId());

        if (request.description() != null) {
            existReview.setDescription(request.description());
        }

        ReviewEntity update = reviewRepository.save(existReview);

        return reviewMapper.toResponseDto(update);
    }

    /**
     * Delete by id
     * 
     * @param id
     */
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public void delete(String id) {
        boolean existsReview = reviewRepository.existsById(id);

        if (!existsReview) {
            throw new ReviewNotFoundException("No se encontró la reseña con id: " + id);
        }

        reviewRepository.deleteById(id);
    }

    public List<ReviewResponseDto> findByHotelId(Long hotelId) {
        return reviewRepository.findByHotelId(hotelId).stream().map(reviewMapper::toResponseDto).toList();
    }

    /**
     * Devuelve una lista de reviews y la media de la calificación de las reseñas
     * 
     * @param Long hotelId 
     * @return ReviewSummaryResponseDto 
     */
    public ReviewSummaryResponseDto getAverageQualification(Long hotelId) {
        List<ReviewResponseDto> reviews = reviewRepository.findByHotelId(hotelId).stream()
                .map(reviewMapper::toResponseDto).toList();

        double averageQualification = reviews.stream().mapToDouble(ReviewResponseDto::qualification).average()
                .orElse(0.0);

        return new ReviewSummaryResponseDto(reviews, averageQualification);
    }
}
