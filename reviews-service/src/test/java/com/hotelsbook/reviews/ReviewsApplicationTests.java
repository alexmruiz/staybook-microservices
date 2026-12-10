package com.hotelsbook.reviews;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		"spring.data.mongodb.uri=mongodb://localhost:27017/reviews-test",
		"spring.data.mongodb.auto-index-creation=false"
})
class ReviewsApplicationTests {

	@Test
	void contextLoads() {
	}

}
