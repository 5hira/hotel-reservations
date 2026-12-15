package edu.estu.bim2005.repo;

import edu.estu.bim2005.model.Guest;
import edu.estu.bim2005.model.Reservation;
import edu.estu.bim2005.model.ReservationStatus;
import edu.estu.bim2005.model.Room;
import edu.estu.bim2005.model.RoomType;

import java.time.LocalDate;
import java.util.List;

public final class JdbcStorage {

    private JdbcStorage() {
    }

    private static String enumName(Enum<?> value) {
        return value == null ? null : value.name();
    }

    public static JdbcRepository<Room> rooms(Database db) {
        return new JdbcRepository<>(
                db, "rooms",
                List.of("room_number", "room_type", "capacity", "nightly_rate_cents", "maintenance"),
                """
                CREATE TABLE IF NOT EXISTS rooms (
                    id INT PRIMARY KEY,
                    room_number VARCHAR(50) NOT NULL,
                    room_type VARCHAR(50) NOT NULL,
                    capacity INT NOT NULL,
                    nightly_rate_cents BIGINT NOT NULL,
                    maintenance BOOLEAN NOT NULL
                )""",
                rs -> new Room(
                        rs.getInt("id"),
                        rs.getString("room_number"),
                        RoomType.valueOf(rs.getString("room_type")),
                        rs.getInt("capacity"),
                        rs.getLong("nightly_rate_cents"),
                        rs.getBoolean("maintenance")),
                (ps, r) -> {
                    ps.setString(1, r.roomNumber());
                    ps.setString(2, enumName(r.type()));
                    ps.setInt(3, r.capacity());
                    ps.setLong(4, r.nightlyRateCents());
                    ps.setBoolean(5, r.maintenance());
                },
                Room::id,
                (r, id) -> new Room(id, r.roomNumber(), r.type(), r.capacity(),
                        r.nightlyRateCents(), r.maintenance()));
    }

    public static JdbcRepository<Guest> guests(Database db) {
        return new JdbcRepository<>(
                db, "guests",
                List.of("full_name", "email", "phone", "city"),
                """
                CREATE TABLE IF NOT EXISTS guests (
                    id INT PRIMARY KEY,
                    full_name VARCHAR(255) NOT NULL,
                    email VARCHAR(255) NOT NULL,
                    phone VARCHAR(255) NOT NULL,
                    city VARCHAR(255) NOT NULL
                )""",
                rs -> new Guest(
                        rs.getInt("id"),
                        rs.getString("full_name"),
                        rs.getString("email"),
                        rs.getString("phone"),
                        rs.getString("city")),
                (ps, g) -> {
                    ps.setString(1, g.fullName());
                    ps.setString(2, g.email());
                    ps.setString(3, g.phone());
                    ps.setString(4, g.city());
                },
                Guest::id,
                (g, id) -> new Guest(id, g.fullName(), g.email(), g.phone(), g.city()));
    }

    public static JdbcRepository<Reservation> reservations(Database db) {
        return new JdbcRepository<>(
                db, "reservations",
                List.of("room_id", "guest_id", "check_in", "check_out",
                        "guest_count", "total_price_cents", "status"),
                """
                CREATE TABLE IF NOT EXISTS reservations (
                    id INT PRIMARY KEY,
                    room_id INT NOT NULL,
                    guest_id INT NOT NULL,
                    check_in DATE NOT NULL,
                    check_out DATE NOT NULL,
                    guest_count INT NOT NULL,
                    total_price_cents BIGINT NOT NULL,
                    status VARCHAR(50) NOT NULL
                )""",
                rs -> new Reservation(
                        rs.getInt("id"),
                        rs.getInt("room_id"),
                        rs.getInt("guest_id"),
                        rs.getObject("check_in", LocalDate.class),
                        rs.getObject("check_out", LocalDate.class),
                        rs.getInt("guest_count"),
                        rs.getLong("total_price_cents"),
                        ReservationStatus.valueOf(rs.getString("status"))),
                (ps, r) -> {
                    ps.setInt(1, r.roomId());
                    ps.setInt(2, r.guestId());
                    ps.setObject(3, r.checkIn());
                    ps.setObject(4, r.checkOut());
                    ps.setInt(5, r.guestCount());
                    ps.setLong(6, r.totalPriceCents());
                    ps.setString(7, enumName(r.status()));
                },
                Reservation::id,
                (r, id) -> new Reservation(id, r.roomId(), r.guestId(), r.checkIn(), r.checkOut(),
                        r.guestCount(), r.totalPriceCents(), r.status()));
    }
}