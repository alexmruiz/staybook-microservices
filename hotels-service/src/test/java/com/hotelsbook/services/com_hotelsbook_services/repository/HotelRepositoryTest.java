package com.hotelsbook.services.com_hotelsbook_services.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import com.hotelsbook.services.com_hotelsbook_services.dto.request.HotelFilterRequestDto;
import com.hotelsbook.services.com_hotelsbook_services.entity.Address;
import com.hotelsbook.services.com_hotelsbook_services.entity.Amenity;
import com.hotelsbook.services.com_hotelsbook_services.entity.City;
import com.hotelsbook.services.com_hotelsbook_services.entity.Hotel;
import com.hotelsbook.services.com_hotelsbook_services.entity.RoomType;
import com.hotelsbook.services.com_hotelsbook_services.entity.RoomTypeName;
import com.hotelsbook.services.com_hotelsbook_services.mapper.AddressMapper;
import com.hotelsbook.services.com_hotelsbook_services.mapper.AmenityMapper;
import com.hotelsbook.services.com_hotelsbook_services.mapper.CityMapper;
import com.hotelsbook.services.com_hotelsbook_services.mapper.HotelMapper;
import com.hotelsbook.services.com_hotelsbook_services.mapper.RoomTypeMapper;
import com.hotelsbook.services.com_hotelsbook_services.specification.HotelSpecifications;

@DataJpaTest(properties = "spring.sql.init.mode=never")
@Import({HotelMapper.class, AddressMapper.class, CityMapper.class, RoomTypeMapper.class, AmenityMapper.class})
class HotelRepositoryTest {

    @Autowired
    private HotelRepository hotelRepository;

    @Autowired
    private CityRepository cityRepository;

    @Autowired
    private AmenityRepository amenityRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private HotelMapper hotelMapper;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void findAll_WithCombinedFilters_ShouldReturnOnlyMatchingHotels() {
        City madrid = cityRepository.save(new City("Madrid", "España"));
        City barcelona = cityRepository.save(new City("Barcelona", "España"));
        Amenity wifi = amenityRepository.save(new Amenity("Wi-Fi", "Internet"));

        Hotel matching = new Hotel(
                "Grand Madrid Suites",
                "Descripción",
                new Address("Gran Vía", "12", "28013", madrid),
                5,
                100);
        matching.addRoomType(new RoomType(RoomTypeName.SUITE, 2, matching));
        matching.addService(wifi);
        hotelRepository.save(matching);

        Hotel wrongCity = new Hotel(
                "Grand Barcelona Suites",
                "Descripción",
                new Address("Diagonal", "20", "08001", barcelona),
                5,
                100);
        wrongCity.addRoomType(new RoomType(RoomTypeName.SUITE, 2, wrongCity));
        wrongCity.addService(wifi);
        hotelRepository.save(wrongCity);

        Hotel withoutWifi = new Hotel(
                "Grand Madrid Hotel",
                "Descripción",
                new Address("Alcalá", "30", "28014", madrid),
                5,
                100);
        withoutWifi.addRoomType(new RoomType(RoomTypeName.SUITE, 1, withoutWifi));
        hotelRepository.save(withoutWifi);

        HotelFilterRequestDto filter = new HotelFilterRequestDto(5, madrid.getId(), List.of(1L), "GRAND", true);

        Page<Hotel> result = hotelRepository.findAll(
                HotelSpecifications.fromFilter(filter),
                PageRequest.of(0, 10, Sort.by("name")));

        assertThat(result.getContent()).extracting(Hotel::getName).containsExactly("Grand Madrid Suites");
    }

    @Test
    void findAll_WithHasSuiteFalse_ShouldIncludeHotelsWithOtherRoomTypes() {
        City madrid = cityRepository.save(new City("Madrid", "España"));

        Hotel withSuite = new Hotel(
                "Hotel con Suite",
                "Descripción",
                new Address("Gran Vía", "12", "28013", madrid),
                5,
                100);
        withSuite.addRoomType(new RoomType(RoomTypeName.SUITE, 1, withSuite));
        withSuite.addRoomType(new RoomType(RoomTypeName.DOUBLE, 2, withSuite));
        hotelRepository.save(withSuite);

        Hotel withoutSuite = new Hotel(
                "Hotel sin Suite",
                "Descripción",
                new Address("Alcalá", "30", "28014", madrid),
                4,
                80);
        withoutSuite.addRoomType(new RoomType(RoomTypeName.DOUBLE, 2, withoutSuite));
        hotelRepository.save(withoutSuite);

        HotelFilterRequestDto filter = new HotelFilterRequestDto(null, null, null, null, false);

        Page<Hotel> result = hotelRepository.findAll(
                HotelSpecifications.fromFilter(filter),
                PageRequest.of(0, 10, Sort.by("name")));

        assertThat(result.getContent()).extracting(Hotel::getName).containsExactly("Hotel sin Suite");
    }

    @Test
    void findAll_WithNoFiltersAndPageable_ShouldReturnAllHotels() {
        City madrid = cityRepository.save(new City("Madrid", "España"));
        createHotel("Hotel B", madrid, 4, List.of(), RoomTypeName.DOUBLE);
        createHotel("Hotel A", madrid, 3, List.of(), RoomTypeName.SINGLE);

        Page<Hotel> result = findPage(new HotelFilterRequestDto(null, null, null, null, null));

        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent()).extracting(Hotel::getName)
                .containsExactly("Hotel A", "Hotel B");
    }

    @Test
    void findAll_WithEachFilterIndividually_ShouldApplyFilterAndIgnoreNameCase() {
        City madrid = cityRepository.save(new City("Madrid", "España"));
        City barcelona = cityRepository.save(new City("Barcelona", "España"));
        Amenity wifi = amenityRepository.save(new Amenity("Wi-Fi", "Internet"));
        Amenity pool = amenityRepository.save(new Amenity("Piscina", "Piscina exterior"));

        createHotel("Madrid Grand Suites", madrid, 5, List.of(wifi), RoomTypeName.SUITE);
        createHotel("Madrid Budget Inn", madrid, 3, List.of(pool), RoomTypeName.DOUBLE);
        createHotel("Barcelona Grand Hotel", barcelona, 5, List.of(wifi), RoomTypeName.DOUBLE);
        createHotel("Madrid Central", madrid, 4, List.of(wifi, pool), RoomTypeName.SINGLE);

        assertPageNames(new HotelFilterRequestDto(5, null, null, null, null),
                "Barcelona Grand Hotel", "Madrid Grand Suites");
        assertPageNames(new HotelFilterRequestDto(null, madrid.getId(), null, null, null),
                "Madrid Budget Inn", "Madrid Central", "Madrid Grand Suites");
        assertPageNames(new HotelFilterRequestDto(null, null, List.of(wifi.getId()), null, null),
                "Barcelona Grand Hotel", "Madrid Central", "Madrid Grand Suites");
        assertPageNames(new HotelFilterRequestDto(null, null, null, "GRAND", null),
                "Barcelona Grand Hotel", "Madrid Grand Suites");
        assertPageNames(new HotelFilterRequestDto(null, null, null, "grand", null),
                "Barcelona Grand Hotel", "Madrid Grand Suites");
        assertPageNames(new HotelFilterRequestDto(null, null, null, null, true),
                "Madrid Grand Suites");
        assertPageNames(new HotelFilterRequestDto(null, null, null, null, false),
                "Barcelona Grand Hotel", "Madrid Budget Inn", "Madrid Central");
    }

    @Test
    void findAll_WithMultipleAmenities_ShouldRequireEverySelectedAmenity() {
        City madrid = cityRepository.save(new City("Madrid", "España"));
        Amenity wifi = amenityRepository.save(new Amenity("Wi-Fi", "Internet"));
        Amenity pool = amenityRepository.save(new Amenity("Piscina", "Piscina exterior"));

        createHotel("Hotel con ambas", madrid, 4, List.of(wifi, pool), RoomTypeName.DOUBLE);
        createHotel("Hotel solo Wi-Fi", madrid, 4, List.of(wifi), RoomTypeName.DOUBLE);
        createHotel("Hotel solo piscina", madrid, 4, List.of(pool), RoomTypeName.DOUBLE);

        assertPageNames(
                new HotelFilterRequestDto(null, null, List.of(wifi.getId(), pool.getId()), null, null),
                "Hotel con ambas");
    }

    @Test
    void findAll_WithConsecutivePages_ShouldKeepCorrectTotalAndNonOverlappingResults() {
        City madrid = cityRepository.save(new City("Madrid", "España"));
        for (int i = 1; i <= 5; i++) {
            createHotel("Page Hotel " + i, madrid, 4, List.of(), RoomTypeName.DOUBLE);
        }

        Specification<Hotel> noFilters = HotelSpecifications.fromFilter(
                new HotelFilterRequestDto(null, null, null, null, null));
        Page<Hotel> firstPage = hotelRepository.findAll(
                noFilters,
                PageRequest.of(0, 2, Sort.by("name")));
        Page<Hotel> secondPage = hotelRepository.findAll(
                noFilters,
                PageRequest.of(1, 2, Sort.by("name")));

        assertThat(firstPage.getTotalElements()).isEqualTo(5);
        assertThat(secondPage.getTotalElements()).isEqualTo(5);
        assertThat(firstPage.getContent()).extracting(Hotel::getName)
                .containsExactly("Page Hotel 1", "Page Hotel 2");
        assertThat(secondPage.getContent()).extracting(Hotel::getName)
                .containsExactly("Page Hotel 3", "Page Hotel 4");
    }

    @Test
    void findAll_WithPage_ShouldBatchFetchCollectionsAndAddressGraph() {
        City city = cityRepository.save(new City("Madrid", "España"));
        Amenity wifi = amenityRepository.save(new Amenity("Wi-Fi", "Internet"));
        Long wifiId = wifi.getId();

        for (int i = 0; i < 25; i++) {
            Hotel hotel = new Hotel(
                    "Hotel " + i,
                    "Descripción",
                    new Address("Calle " + i, "1", "28013", city),
                    4,
                    100);
            hotel.addRoomType(new RoomType(RoomTypeName.DOUBLE, 2, hotel));
            hotel.addService(wifi);
            hotelRepository.save(hotel);
        }

        entityManager.flush();
        entityManager.clear();
        SessionFactory sessionFactory = entityManagerFactory.unwrap(SessionFactory.class);
        Statistics statistics = sessionFactory.getStatistics();
        boolean statisticsWereEnabled = statistics.isStatisticsEnabled();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        Specification<Hotel> filter = HotelSpecifications.fromFilter(
                new HotelFilterRequestDto(null, null, List.of(wifiId), null, null));
        Pageable pageable = PageRequest.of(0, 20);

        try {
            Page<Hotel> page = hotelRepository.findAll(filter, pageable);
            assertThat(page.getContent()).hasSize(20);
            assertThat(page.getTotalElements()).isEqualTo(25);
            page.getContent().forEach(hotelMapper::toResponseDto);
            assertThat(statistics.getPrepareStatementCount()).isEqualTo(4L);
        } finally {
            statistics.setStatisticsEnabled(statisticsWereEnabled);
        }
    }

    @Test
    void findByAddressCityId_ShouldReturnHotelsFromCity() {
        City city = new City("Madrid", "España");
        city = cityRepository.save(city);

        Address address = new Address("Gran Vía", "12", "28013", city);
        Hotel hotel = new Hotel("Hotel Gran Vía", "Descripción", address, 5, 100);

        hotelRepository.save(hotel);

        List<Hotel> result = hotelRepository.findByAddressCityId(city.getId());

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().getName()).isEqualTo("Hotel Gran Vía");
    }

    @Test
    void countByAddressCity_ShouldCountHotelsInCity() {
        City city = new City("Madrid", "España");
        city = cityRepository.save(city);

        Address address1 = new Address("Gran Vía", "12", "28013", city);
        Address address2 = new Address("Alcalá", "30", "28014", city);

        hotelRepository.save(new Hotel("Hotel 1", "Desc 1", address1, 4, 80));
        hotelRepository.save(new Hotel("Hotel 2", "Desc 2", address2, 5, 120));

        Long count = hotelRepository.countByAddressCity(city);

        assertThat(count).isEqualTo(2L);
    }

    @Test
    void findByNameAndAddressCity_ShouldReturnHotelWhenItExists() {
        City city = new City("Madrid", "España");
        city = cityRepository.save(city);

        Address address = new Address("Gran Vía", "12", "28013", city);
        Hotel hotel = new Hotel("Hotel Gran Vía", "Descripción", address, 5, 100);

        hotelRepository.save(hotel);

        Optional<Hotel> result = hotelRepository.findByNameAndAddressCity("Hotel Gran Vía", city);

        assertThat(result).isPresent();
        assertThat(result.get().getName()).isEqualTo("Hotel Gran Vía");
    }

    @Test
    void findByStarsGreaterThanEqual_ShouldReturnHotelsWithMinimumStars() {
        City city = new City("Madrid", "España");
        city = cityRepository.save(city);

        Address address1 = new Address("Gran Vía", "12", "28013", city);
        Address address2 = new Address("Alcalá", "30", "28014", city);

        hotelRepository.save(new Hotel("Hotel 3", "Desc 3", address1, 3, 50));
        hotelRepository.save(new Hotel("Hotel 5", "Desc 5", address2, 5, 100));

        List<Hotel> result = hotelRepository.findByStarsGreaterThanEqual(4);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().getName()).isEqualTo("Hotel 5");
    }

    private Page<Hotel> findPage(HotelFilterRequestDto filter) {
        return hotelRepository.findAll(
                HotelSpecifications.fromFilter(filter),
                PageRequest.of(0, 20, Sort.by("name")));
    }

    private void assertPageNames(HotelFilterRequestDto filter, String... expectedNames) {
        Page<Hotel> result = findPage(filter);

        assertThat(result.getContent()).extracting(Hotel::getName)
                .containsExactly(expectedNames);
    }

    private Hotel createHotel(
            String name,
            City city,
            int stars,
            List<Amenity> amenities,
            RoomTypeName... roomTypes) {
        Hotel hotel = new Hotel(
                name,
                "Descripción",
                new Address(name, "1", "28013", city),
                stars,
                100);
        for (RoomTypeName roomType : roomTypes) {
            hotel.addRoomType(new RoomType(roomType, 2, hotel));
        }
        amenities.forEach(hotel::addService);
        return hotelRepository.save(hotel);
    }
}