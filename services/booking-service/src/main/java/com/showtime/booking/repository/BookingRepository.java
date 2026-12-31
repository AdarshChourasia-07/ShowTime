package com.showtime.booking.repository;

import com.showtime.booking.domain.Booking;
import com.showtime.booking.domain.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    List<Booking> findTop50ByUserIdOrderByCreatedAtDesc(String userId);

    List<Booking> findByShowIdAndStatusIn(long showId, List<BookingStatus> statuses);

    @Query("select b.id from Booking b where b.status = :status and b.expiresAt < :now")
    List<UUID> findIdsByStatusExpiredBefore(@Param("status") BookingStatus status, @Param("now") OffsetDateTime now);
}
