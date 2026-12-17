package edu.estu.bim2005.repo;

import edu.estu.bim2005.exceptions.BusinessRuleException;
import edu.estu.bim2005.model.Guest;
import edu.estu.bim2005.model.Reservation;
import edu.estu.bim2005.model.ReservationStatus;
import edu.estu.bim2005.model.Room;
import edu.estu.bim2005.model.RoomType;
import edu.estu.bim2005.service.HotelService;
import edu.estu.bim2005.service.ReportService;
import edu.estu.bim2005.service.impl.HotelServiceImpl;
import edu.estu.bim2005.service.impl.ReportServiceImpl;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class StorageIntegrationTest {

    @TempDir
    Path tempDir;

    @Test
    void fileStoragePersistsAndRecoversIdsAcrossRestart() {
        Path fileDir = tempDir.resolve("file-data");

        FileRepository<Room> r1 = createRoomFileRepo(fileDir);
        FileRepository<Guest> g1 = createGuestFileRepo(fileDir);
        FileRepository<Reservation> res1 = createReservationFileRepo(fileDir);
        try (AutoSaver saver = new AutoSaver(List.of(r1, g1, res1), 60)) {
            saver.start();
            HotelService svc1 = new HotelServiceImpl(r1, g1, res1);
            Room room = svc1.addRoom(new Room(0, "101", RoomType.DELUXE, 2, 15000, false));
            Guest guest = svc1.addGuest(new Guest(0, "Hiranur Ersoy", "hira@estu.edu.tr", "5551234567", "Eskisehir"));
            Reservation booked = svc1.createReservation(
                    guest.id(), room.id(), LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 23), 2);
            assertEquals(1, booked.id());
            assertEquals(45000, booked.totalPriceCents());
        }

        FileRepository<Room> r2 = createRoomFileRepo(fileDir);
        FileRepository<Guest> g2 = createGuestFileRepo(fileDir);
        FileRepository<Reservation> res2 = createReservationFileRepo(fileDir);
        HotelService svc2 = new HotelServiceImpl(r2, g2, res2);
        ReportService rep2 = new ReportServiceImpl(r2, g2, res2, () -> LocalDate.of(2026, 12, 21));

        assertEquals(1, svc2.getAllRooms().size());
        assertEquals(1, svc2.getAllGuests().size());
        assertEquals(1, svc2.getAllReservations().size());
        assertEquals(Map.of(RoomType.DELUXE, 45000L), rep2.revenueByRoomType());
        assertEquals(1.0, rep2.occupancyToday(), 1e-6);

        Room second = svc2.addRoom(new Room(0, "102", RoomType.STANDARD, 2, 10000, false));
        assertEquals(2, second.id());
    }

    @Test
    void jdbcStoragePersistsAndRecoversIdsAcrossRestart() throws Exception {
        Path dbDir = tempDir.resolve("h2-data");

        try (Database db1 = new Database(dbDir)) {
            JdbcRepository<Room> r1 = JdbcStorage.rooms(db1);
            JdbcRepository<Guest> g1 = JdbcStorage.guests(db1);
            JdbcRepository<Reservation> res1 = JdbcStorage.reservations(db1);
            HotelService svc1 = new HotelServiceImpl(r1, g1, res1, db1);

            Room room = svc1.addRoom(new Room(0, "201", RoomType.SUITE, 4, 25000, false));
            Guest guest = svc1.addGuest(new Guest(0, "Mohamed", "mohamed@estu.edu.tr", "5550000001", "Eskisehir"));
            Reservation booked = svc1.createReservation(
                    guest.id(), room.id(), LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 22), 2);
            svc1.checkIn(booked.id());
        }

        try (Database db2 = new Database(dbDir)) {
            JdbcRepository<Room> r2 = JdbcStorage.rooms(db2);
            JdbcRepository<Guest> g2 = JdbcStorage.guests(db2);
            JdbcRepository<Reservation> res2 = JdbcStorage.reservations(db2);
            HotelService svc2 = new HotelServiceImpl(r2, g2, res2, db2);

            Reservation reloaded = svc2.findReservationById(1).orElseThrow();
            assertEquals(ReservationStatus.CHECKED_IN, reloaded.status());
            assertEquals(50000, reloaded.totalPriceCents());

            Room nextRoom = svc2.addRoom(new Room(0, "202", RoomType.STANDARD, 2, 10000, false));
            assertEquals(2, nextRoom.id());
        }
    }

    @Test
    void jdbcTransactionRollsBackOnFailure() throws Exception {
        Path dbDir = tempDir.resolve("h2-rollback");
        try (Database db = new Database(dbDir)) {
            JdbcRepository<Room> rooms = JdbcStorage.rooms(db);
            assertThrows(IllegalStateException.class, () -> db.inTransaction(() -> {
                rooms.save(new Room(0, "301", RoomType.STANDARD, 2, 10000, false));
                throw new IllegalStateException("simulated failure");
            }));
            assertEquals(0, rooms.count());
        }
    }

    @Test
    void deleteProtectionOnlyBlocksEntityWithActiveReservation() {
        HotelService svc = new HotelServiceImpl();
        Room r1 = svc.addRoom(new Room(0, "101", RoomType.STANDARD, 2, 10000, false));
        Room r2 = svc.addRoom(new Room(0, "102", RoomType.STANDARD, 2, 10000, false));
        Guest g1 = svc.addGuest(new Guest(0, "Guest One", "g1@estu.edu.tr", "5551111111", "Eskisehir"));
        Guest g2 = svc.addGuest(new Guest(0, "Guest Two", "g2@estu.edu.tr", "5552222222", "Eskisehir"));

        Reservation res = svc.createReservation(
                g1.id(), r1.id(), LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 22), 1);
        svc.checkIn(res.id());

        assertThrows(BusinessRuleException.class, () -> svc.deleteRoom(r1.id()));
        assertThrows(BusinessRuleException.class, () -> svc.deleteGuest(g1.id()));
        assertDoesNotThrow(() -> svc.deleteRoom(r2.id()));
        assertDoesNotThrow(() -> svc.deleteGuest(g2.id()));
    }

    private static FileRepository<Room> createRoomFileRepo(Path dir) {
        return new FileRepository<>(dir.resolve("rooms.json"), Room.class, Room::id,
                (r, id) -> new Room(id, r.roomNumber(), r.type(), r.capacity(),
                        r.nightlyRateCents(), r.maintenance()));
    }

    private static FileRepository<Guest> createGuestFileRepo(Path dir) {
        return new FileRepository<>(dir.resolve("guests.json"), Guest.class, Guest::id,
                (g, id) -> new Guest(id, g.fullName(), g.email(), g.phone(), g.city()));
    }

    private static FileRepository<Reservation> createReservationFileRepo(Path dir) {
        return new FileRepository<>(dir.resolve("reservations.json"), Reservation.class, Reservation::id,
                (res, id) -> new Reservation(id, res.roomId(), res.guestId(), res.checkIn(),
                        res.checkOut(), res.guestCount(), res.totalPriceCents(), res.status()));
    }
}