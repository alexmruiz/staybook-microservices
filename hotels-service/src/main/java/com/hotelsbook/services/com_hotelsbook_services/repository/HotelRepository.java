package com.hotelsbook.services.com_hotelsbook_services.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;

import com.hotelsbook.services.com_hotelsbook_services.entity.City;
import com.hotelsbook.services.com_hotelsbook_services.entity.Hotel;
import com.hotelsbook.services.com_hotelsbook_services.entity.RoomTypeName;

public interface HotelRepository extends JpaRepository<Hotel, Long>, JpaSpecificationExecutor<Hotel> {

    @Override
    @EntityGraph(attributePaths = {"address", "address.city"})
    Page<Hotel> findAll(Specification<Hotel> spec, Pageable pageable);

    List<Hotel> findByAddressCityId(Long cityId);
    Long countByAddressCity(City city);
    Optional<Hotel> findByNameAndAddressCity(String name, City city);
    List<Hotel> findByStarsGreaterThanEqual(Integer stars);

    @Query("""
    SELECT h
    FROM Hotel h
    JOIN h.roomTypes roomType
    WHERE (:roomType IS NULL OR roomType.type = :roomType)
    GROUP BY h
    HAVING SUM(roomType.quantity) >= :minimumRooms
    """)
    Page<Hotel> findByMinimumRoomCapacity(
        @Param("roomType") RoomTypeName roomType,
        @Param("minimumRooms") Integer minimumRooms,
        Pageable pageable);
}
