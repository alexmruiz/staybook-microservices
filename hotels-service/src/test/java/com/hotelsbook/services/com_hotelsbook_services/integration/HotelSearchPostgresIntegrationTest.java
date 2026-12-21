package com.hotelsbook.services.com_hotelsbook_services.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.hotelsbook.services.com_hotelsbook_services.entity.Address;
import com.hotelsbook.services.com_hotelsbook_services.entity.City;
import com.hotelsbook.services.com_hotelsbook_services.entity.Hotel;
import com.hotelsbook.services.com_hotelsbook_services.repository.CityRepository;
import com.hotelsbook.services.com_hotelsbook_services.repository.HotelRepository;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "spring.config.import=optional:configserver:",
                "spring.cloud.config.enabled=false",
                "spring.flyway.enabled=true",
                "spring.jpa.hibernate.ddl-auto=validate",
                "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
                "spring.jpa.hibernate.naming.implicit-strategy=org.hibernate.boot.model.naming.ImplicitNamingStrategyLegacyJpaImpl",
                "spring.jpa.hibernate.naming.physical-strategy=org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl",
                "spring.sql.init.mode=never",
                "jwt.secret=01234567890123456789012345678901",
                "countries-now.base-url=https://countriesnow.space/api/v0.1"
        })
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class HotelSearchPostgresIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configurePostgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.datasource.driver-class-name", postgres::getDriverClassName);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CityRepository cityRepository;

    @Autowired
    private HotelRepository hotelRepository;

    @Test
    @Transactional
    @WithMockUser(roles = "USER")
    void searchByCityAndStars_ShouldReturnOnlyMatchingHotelsAndTotal() throws Exception {
        City madrid = cityRepository.save(new City("Madrid integration", "España"));
        City barcelona = cityRepository.save(new City("Barcelona integration", "España"));

        hotelRepository.save(new Hotel(
                "Madrid Five-Star",
                "Hotel de prueba",
                new Address("Calle Madrid 5", "1", "28001", madrid),
                5,
                100));
        hotelRepository.save(new Hotel(
                "Madrid Four-Star",
                "Hotel de prueba",
                new Address("Calle Madrid 4", "2", "28002", madrid),
                4,
                80));
        hotelRepository.save(new Hotel(
                "Barcelona Five-Star",
                "Hotel de prueba",
                new Address("Calle Barcelona 5", "3", "08001", barcelona),
                5,
                90));

        mockMvc.perform(get("/api/hotels")
                        .param("cityId", madrid.getId().toString())
                        .param("stars", "5")
                        .param("page", "0")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Madrid Five-Star"))
                .andExpect(jsonPath("$.content[0].stars").value(5));
    }
}
