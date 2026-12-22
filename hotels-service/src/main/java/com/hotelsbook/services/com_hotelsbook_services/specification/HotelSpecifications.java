package com.hotelsbook.services.com_hotelsbook_services.specification;

import java.util.List;
import java.util.Locale;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import org.springframework.data.jpa.domain.Specification;

import com.hotelsbook.services.com_hotelsbook_services.dto.request.HotelFilterRequestDto;
import com.hotelsbook.services.com_hotelsbook_services.entity.Amenity;
import com.hotelsbook.services.com_hotelsbook_services.entity.Hotel;
import com.hotelsbook.services.com_hotelsbook_services.entity.RoomType;
import com.hotelsbook.services.com_hotelsbook_services.entity.RoomTypeName;

public final class HotelSpecifications {

    private HotelSpecifications() {
    }

    public static Specification<Hotel> hasStars(Integer stars) {
        return (root, query, cb) -> stars == null ? null : cb.equal(root.get("stars"), stars);
    }

    public static Specification<Hotel> inCity(Long cityId) {
        return (root, query, cb) -> cityId == null ? null : cb.equal(root.get("address").get("city").get("id"), cityId);
    }

    public static Specification<Hotel> hasAmenities(List<Long> amenitiesId) {
        return (root, query, cb) -> {
            if (amenitiesId == null || amenitiesId.isEmpty()) {
                return null;
            }

            Subquery<Long> matchingAmenityCount = query.subquery(Long.class);
            Root<Hotel> hotelWithAmenities = matchingAmenityCount.from(Hotel.class);
            Join<Hotel, Amenity> amenity = hotelWithAmenities.join("amenities", JoinType.INNER);
            matchingAmenityCount.select(cb.countDistinct(amenity.get("id")))
                    .where(cb.equal(hotelWithAmenities.get("id"), root.get("id")), amenity.get("id").in(amenitiesId));

            long distinctAmenityCount = amenitiesId.stream().distinct().count();
            return cb.equal(matchingAmenityCount, distinctAmenityCount);
        };
    }

    public static Specification<Hotel> nameContains(String name) {
        return (root, query, cb) -> {
            if (name == null || name.isBlank()) {
                return null;
            }

            String pattern = "%" + name.trim().toLowerCase(Locale.ROOT) + "%";
            return cb.like(cb.lower(root.<String>get("name")), pattern);
        };
    }

    public static Specification<Hotel> hasSuite(Boolean hasSuite) {
        return (root, query, cb) -> {
            if (hasSuite == null) {
                return null;
            }

            Subquery<Integer> suiteQuery = query.subquery(Integer.class);
            Root<RoomType> roomType = suiteQuery.from(RoomType.class);
            suiteQuery.select(cb.literal(1)).where(cb.equal(roomType.get("hotel"), root),
                    cb.equal(roomType.get("type"), RoomTypeName.SUITE));

            return hasSuite ? cb.exists(suiteQuery) : cb.not(cb.exists(suiteQuery));
        };
    }

    public static Specification<Hotel> fromFilter(HotelFilterRequestDto filter) {
        if (filter == null) {
            return (root, query, cb) -> cb.conjunction();
        }

        Specification<Hotel> specification = (root, query, cb) -> cb.conjunction();
        return specification.and(hasStars(filter.stars())).and(inCity(filter.cityId()))
                .and(hasAmenities(filter.amenitiesId())).and(nameContains(filter.name()))
                .and(hasSuite(filter.hasSuite()));
    }
}
