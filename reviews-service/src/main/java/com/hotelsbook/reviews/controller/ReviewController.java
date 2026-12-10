package com.hotelsbook.reviews.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.hotelsbook.reviews.dto.request.ReviewRequestDto;
import com.hotelsbook.reviews.dto.response.ReviewResponseDto;
import com.hotelsbook.reviews.dto.response.ReviewSummaryResponseDto;
import com.hotelsbook.reviews.service.ReviewService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewResponseDto create(@Valid @RequestBody ReviewRequestDto request) {
        return reviewService.create(request);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ReviewResponseDto> findById(@PathVariable String id) {
        return ResponseEntity.ok(reviewService.findById(id));
    }

    @GetMapping
    public ResponseEntity<List<ReviewResponseDto>> findAll() {
        return ResponseEntity.ok(reviewService.findAll());
    }

    @PutMapping("/{id}")
    public ResponseEntity<ReviewResponseDto> update(
            @PathVariable String id,
            @Valid @RequestBody ReviewRequestDto request) {
        return ResponseEntity.ok(reviewService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        reviewService.delete(id);
    }

    @GetMapping("/hotel/{hotelId}")
    public ResponseEntity<List<ReviewResponseDto>> findByHotelId(@PathVariable("hotelId") Long hotelId) {
        return ResponseEntity.ok(reviewService.findByHotelId(hotelId));
    }

    @GetMapping("/hotel/{hotelId}/summary")
        public ResponseEntity<ReviewSummaryResponseDto> getAverageQualification(@PathVariable("hotelId") Long hotelId) {
        return ResponseEntity.ok(reviewService.getAverageQualification(hotelId));
    }

}   
