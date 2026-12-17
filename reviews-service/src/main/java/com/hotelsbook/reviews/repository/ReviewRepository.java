package com.hotelsbook.reviews.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.hotelsbook.reviews.entity.ReviewEntity;

public interface ReviewRepository extends MongoRepository<ReviewEntity, String> {

    List<ReviewEntity> findByHotelId(Long hotelId);

    boolean existsByHotelIdAndUserId(Long hotelId, Long userId);
}
