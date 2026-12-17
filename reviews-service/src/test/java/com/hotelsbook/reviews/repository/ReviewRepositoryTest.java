package com.hotelsbook.reviews.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.hotelsbook.reviews.entity.ReviewEntity;

@DataMongoTest(properties = "spring.config.import=optional:configserver:")
@Testcontainers(disabledWithoutDocker = true)
class ReviewRepositoryTest {

    @Container
    static final MongoDBContainer mongo =
            new MongoDBContainer("mongo:7.0");

    @DynamicPropertySource
    static void configureMongo(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", mongo::getReplicaSetUrl);
    }

    @Autowired
    private ReviewRepository repository;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    @Test
    void findByHotelId_whenExists_returnsList() {
        // given
        ReviewEntity r1 = new ReviewEntity(10L, 4.5);
        ReviewEntity r2 = new ReviewEntity(10L, 3.0);
        r1.setUserId(1L);
        r2.setUserId(1L);
        repository.save(r1);
        repository.save(r2);

        // when
        List<ReviewEntity> results = repository.findByHotelId(10L);

        // then
        assertThat(results).hasSize(2);
        assertThat(results).extracting(ReviewEntity::getHotelId).containsOnly(10L);
        assertThat(r1.getId()).isNotBlank();
    }

    @Test
    void findByHotelId_whenNotExists_returnsEmpty() {
        // given
        ReviewEntity r = new ReviewEntity(20L, 5.0);
        r.setUserId(1L);
        repository.save(r);

        // when
        List<ReviewEntity> results = repository.findByHotelId(99L);

        // then
        assertThat(results).isEmpty();
    }
}
