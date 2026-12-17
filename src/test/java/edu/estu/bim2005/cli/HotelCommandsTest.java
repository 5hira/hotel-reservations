package edu.estu.bim2005.cli;

import edu.estu.bim2005.exceptions.BusinessRuleException;
import edu.estu.bim2005.exceptions.ValidationException;
import edu.estu.bim2005.model.Guest;
import edu.estu.bim2005.model.RoomType;
import edu.estu.bim2005.service.HotelService;
import edu.estu.bim2005.service.ReportService;
import edu.estu.bim2005.service.impl.HotelServiceImpl;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HotelCommandsTest {

    private static ReportService stubReportService() {
        return new ReportService() {
            @Override
            public Map<RoomType, Long> revenueByRoomType() {
                return Map.of(RoomType.DELUXE, 45000L);
            }

            @Override
            public List<Guest> topGuestsTop5() {
                return List.of();
            }

            @Override
            public double occupancyToday() {
                return 0.5;
            }

            @Override
            public void CVSexport(Path targetPath) {
            }
        };
    }

    @Test
    void addsRoomGuestAndCompletesReservationLifecycle() {
        ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
        HotelService service = new HotelServiceImpl();
        HotelCommands commands = new HotelCommands(service, stubReportService(), new PrintStream(outBuf));

        commands.room(List.of("add", "101", "DELUXE", "2", "15000"));
        commands.guest(List.of("add", "Hiranur Ersoy", "hira@estu.edu.tr", "5551234567", "Eskisehir"));
        commands.reserve(List.of("1", "1", "2026-12-20", "2026-12-23", "2"));
        commands.checkin(List.of("1"));
        commands.checkout(List.of("1"));

        String output = outBuf.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("Added room #1"));
        assertTrue(output.contains("Registered guest #1"));
        assertTrue(output.contains("Reservation #1 CONFIRMED"));
        assertTrue(output.contains("Checked in reservation #1"));
        assertTrue(output.contains("Checked out reservation #1"));
    }

    @Test
    void rejectsOverbookingAndInvalidRoomTypes() {
        HotelService service = new HotelServiceImpl();
        HotelCommands commands = new HotelCommands(service, stubReportService(),
                new PrintStream(new ByteArrayOutputStream()));

        assertThrows(ValidationException.class,
                () -> commands.room(List.of("add", "102", "PENTHOUSE", "2", "15000")));

        commands.room(List.of("add", "101", "STANDARD", "2", "10000"));
        commands.guest(List.of("add", "Hiranur Ersoy", "hira@estu.edu.tr", "5551234567", "Eskisehir"));
        commands.reserve(List.of("1", "1", "2026-12-20", "2026-12-23", "2"));

        assertThrows(BusinessRuleException.class,
                () -> commands.reserve(List.of("1", "1", "2026-12-21", "2026-12-24", "1")));
    }

    @Test
    void formatsReportCommandsAsPercentagesAndCurrency() {
        ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
        HotelCommands commands = new HotelCommands(
                new HotelServiceImpl(), stubReportService(), new PrintStream(outBuf));

        commands.report(List.of("revenue"));
        commands.report(List.of("occupancy"));

        String output = outBuf.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("DELUXE     : $450.00"));
        assertTrue(output.contains("Today's Occupancy Rate: 50.0%"));
    }
}