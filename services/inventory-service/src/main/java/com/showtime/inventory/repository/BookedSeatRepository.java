package com.showtime.inventory.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class BookedSeatRepository {

    private final JdbcTemplate jdbc;

    public BookedSeatRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Long> bookedSeats(long showId) {
        return jdbc.queryForList("select seat_id from booked_seat where show_id = ?", Long.class, showId);
    }

    public List<Long> bookedAmong(long showId, List<Long> seatIds) {
        if (seatIds.isEmpty()) {
            return List.of();
        }
        return jdbc.queryForList("select seat_id from booked_seat where show_id = ? and seat_id = any(?)",
                Long.class, showId, seatIds.toArray(new Long[0]));
    }

    public int countForBooking(UUID bookingId) {
        Integer count = jdbc.queryForObject("select count(*) from booked_seat where booking_id = ?",
                Integer.class, bookingId);
        return count == null ? 0 : count;
    }

    /** Throws DuplicateKeyException if any seat is already booked (primary key violation). */
    public void insert(long showId, List<Long> seatIds, UUID bookingId) {
        jdbc.batchUpdate("insert into booked_seat (show_id, seat_id, booking_id) values (?, ?, ?)",
                seatIds, seatIds.size(), (ps, seatId) -> {
                    ps.setLong(1, showId);
                    ps.setLong(2, seatId);
                    ps.setObject(3, bookingId);
                });
    }

    public record Released(long showId, List<Long> seatIds) {
    }

    /** Frees a cancelled booking's seats; returns what was freed so the seat map can be updated. */
    public List<Released> deleteForBooking(UUID bookingId) {
        List<long[]> rows = jdbc.query("delete from booked_seat where booking_id = ? returning show_id, seat_id",
                (rs, i) -> new long[]{rs.getLong("show_id"), rs.getLong("seat_id")}, bookingId);
        return rows.stream()
                .collect(java.util.stream.Collectors.groupingBy(r -> r[0],
                        java.util.stream.Collectors.mapping(r -> r[1], java.util.stream.Collectors.toList())))
                .entrySet().stream()
                .map(e -> new Released(e.getKey(), e.getValue()))
                .toList();
    }
}
