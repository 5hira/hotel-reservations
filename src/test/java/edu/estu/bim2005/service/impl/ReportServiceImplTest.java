package edu.estu.bim2005.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.estu.bim2005.exceptions.ValidationException;
import edu.estu.bim2005.model.Guest;
import edu.estu.bim2005.model.Reservation;
import edu.estu.bim2005.model.ReservationStatus;
import edu.estu.bim2005.model.Room;
import edu.estu.bim2005.model.RoomType;

public class ReportServiceImplTest {
    private Map<Integer, Room> rooms;
    private Map<Integer, Guest> guests;
    private Map<Integer, Reservation> reservations;
    private ReportServiceImpl reportService;

    @BeforeEach
    void setUp(){
        rooms =new HashMap<>();
        guests= new HashMap<>();
        reservations = new HashMap<>();
        reportService = new ReportServiceImpl(rooms, guests, reservations);
    }

    @Test
    void revenueByRoomType(){
        rooms.put(1, new Room(1, "101", RoomType.DELUXE, 3, 10000L, false));
        rooms.put(2, new Room(2, "202", RoomType.STANDARD, 3, 10000L, false));

        guests.put(1, new Guest(1, "Bejan", "bejann@gmail.com", "538 000 00 00", "eskişehir"));

        reservations.put(1, new Reservation(1, 2, 1, LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 17), 3, 20000L, ReservationStatus.CONFIRMED));
        reservations.put(2, new Reservation(2, 2, 1, LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 17), 3, 30000L, ReservationStatus.CANCELLED));
        reservations.put(3, new Reservation(3, 1, 1, LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 17), 3, 50000L, ReservationStatus.CHECKED_IN));
    
        Map<RoomType, Long> revenue = reportService.revenueByRoomType();
        assertEquals(20000L, revenue.get(RoomType.STANDARD));
        assertEquals(50000L, revenue.get(RoomType.DELUXE));
    }

    @Test
    void topGuestsTop5(){
        guests.put(1, new Guest(1, "Bejan", "bejann@gmail.com", "538 000 00 00", "eskişehir"));
        guests.put(2, new Guest(2, "Ayşe", "aysee@gmail.com", "530 000 00 00", "istanbul"));
        guests.put(3, new Guest(3, "Mehmet", "mehmett@gmail.com", "541 000 00 00", "ankara"));
        guests.put(4, new Guest(4, "Ali", "alii@gmail.com", "505 000 00 00", "antalya"));
        guests.put(5, new Guest(5, "Ada", "adaa@gmail.com", "506 000 00 00", "gaziantep"));
        guests.put(6, new Guest(6, "Kadir", "kadirr@gmail.com", "532 000 00 00", "trabzon"));
        guests.put(7, new Guest(7, "Elif", "eliff@gmail.com", "539 000 00 00", "edirne"));

        rooms.put(1, new Room(1, "101", RoomType.SUITE, 3, 40000L, false));

        reservations.put(1, new Reservation(1, 1, 1, LocalDate.of(2026, 9 ,11), LocalDate.of(2026, 9, 17), 3, 10000L, ReservationStatus.CHECKED_IN));
        reservations.put(2, new Reservation(2, 1, 2, LocalDate.of(2026, 9 ,11), LocalDate.of(2026, 9, 17), 3, 20000L, ReservationStatus.CHECKED_IN));
        reservations.put(3, new Reservation(3, 1, 3, LocalDate.of(2026, 9 ,11), LocalDate.of(2026, 9, 17), 3, 30000L, ReservationStatus.CHECKED_IN));
        reservations.put(4, new Reservation(4, 1, 4, LocalDate.of(2026, 9 ,11), LocalDate.of(2026, 9, 17), 3, 40000L, ReservationStatus.CHECKED_IN));
        reservations.put(5, new Reservation(5, 1, 5, LocalDate.of(2026, 9 ,11), LocalDate.of(2026, 9, 17), 3, 50000L, ReservationStatus.CHECKED_IN));
        reservations.put(6, new Reservation(6, 1, 6, LocalDate.of(2026, 9 ,11), LocalDate.of(2026, 9, 17), 3, 60000L, ReservationStatus.CHECKED_IN));
        reservations.put(7, new Reservation(7, 1, 7, LocalDate.of(2026, 9 ,11), LocalDate.of(2026, 9, 17), 3, 70000L, ReservationStatus.CANCELLED));

        List<Guest> result = reportService.topGuestsTop5();
        assertEquals(5, result.size());
        assertEquals(6, result.get(0).id());
        assertEquals(2, result.get(4).id());
    }

    @Test
    void occupancyTodayWhenNoRooms(){
        assertEquals(0.0, reportService.occupancyToday());
    }

    @Test
    void occupancyTodayReturnsCorrectRate(){
        rooms.put(1, new Room(1, "101", RoomType.DELUXE, 3, 10000L, false));
        rooms.put(2, new Room(2, "101", RoomType.DELUXE, 3, 10000L, false));

        guests.put(7, new Guest(7, "Elif", "eliff@gmail.com", "539 000 00 00", "edirne"));

        LocalDate today = LocalDate.now();

        reservations.put(1, new Reservation(1, 1, 1, today.minusDays(1), today.plusDays(1), 3, 10000L, ReservationStatus.CHECKED_IN));
        reservations.put(2, new Reservation(2, 1, 2, today.minusDays(1), today.plusDays(1), 3, 20000L, ReservationStatus.CANCELLED));

        assertEquals(0.5, reportService.occupancyToday());
    }

    @Test
    void cvsExportWhenPathIsNull(){
        assertThrows(ValidationException.class, () -> {
            reportService.CVSexport(null);
        });
    }

    @Test
    void cvsExportCreatesFileWithHeaderAndRows(@TempDir Path tempDir) throws Exception{
        Path target = tempDir.resolve("report.csv");

        reservations.put(1, new Reservation(1, 1, 1, LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 17), 3, 10000L, ReservationStatus.CHECKED_IN));
        reservations.put(2, new Reservation(2, 2, 2, LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 17), 3, 10000L, ReservationStatus.CHECKED_IN));

        reportService.CVSexport(target);

        assertTrue(Files.exists(target));

        List<String> lines = Files.readAllLines(target);

        assertEquals(3, lines.size());
    }
}
