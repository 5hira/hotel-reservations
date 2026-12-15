package edu.estu.bim2005.cli;

import edu.estu.bim2005.annotation.AnnotationValidator;
import edu.estu.bim2005.annotation.Command;
import edu.estu.bim2005.exceptions.ValidationException;
import edu.estu.bim2005.model.Guest;
import edu.estu.bim2005.model.Reservation;
import edu.estu.bim2005.model.Room;
import edu.estu.bim2005.model.RoomType;
import edu.estu.bim2005.service.HotelService;
import edu.estu.bim2005.service.ReportService;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class HotelCommands {

    private final HotelService hotelService;
    private final ReportService reportService;
    private final PrintStream out;

    public HotelCommands(HotelService hotelService, ReportService reportService) {
        this(hotelService, reportService, System.out);
    }

    public HotelCommands(HotelService hotelService, ReportService reportService, PrintStream out) {
        this.hotelService = hotelService;
        this.reportService = reportService;
        this.out = out;
    }

    @Command(
        name = "room",
        usage = "room <add|list|available|delete> ...",
        description = "Add, list, search available, or delete hotel rooms"
    )
    public void room(List<String> args) {
        if (args.isEmpty()) {
            throw new ValidationException("Usage: room add <number> <STANDARD|DELUXE|SUITE> <cap> <rateCents> [maint] | room list | room available <checkIn> <checkOut> <guests> | room delete <id>");
        }
        String sub = args.get(0).toLowerCase(Locale.ROOT);
        switch (sub) {
            case "add" -> {
                if (args.size() < 5 || args.size() > 6) {
                    throw new ValidationException("Usage: room add <roomNumber> <STANDARD|DELUXE|SUITE> <capacity> <nightlyRateCents> [maintenance:true|false]");
                }
                String roomNumber = args.get(1);
                RoomType type;
                try {
                    type = RoomType.valueOf(args.get(2).toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    throw new ValidationException("Invalid room type '" + args.get(2) + "'. Expected STANDARD, DELUXE, or SUITE.");
                }
                int capacity = Integer.parseInt(args.get(3));
                long rateCents = Long.parseLong(args.get(4));
                boolean maintenance = args.size() == 6 && Boolean.parseBoolean(args.get(5));

                int nextId = hotelService.getAllRooms().stream().mapToInt(Room::id).max().orElse(0) + 1;
                Room candidate = new Room(nextId, roomNumber, type, capacity, rateCents, maintenance);
                AnnotationValidator.validate(candidate);
                Room created = hotelService.addRoom(candidate);
                out.printf("Added room #%d (%s, %s, cap=%d, rate=%s, maintenance=%s)%n",
                        created.id(), created.roomNumber(), created.type(), created.capacity(),
                        formatMoney(created.nightlyRateCents()), created.maintenance());
            }
            case "list" -> printRooms(hotelService.getAllRooms());
            case "available" -> {
                if (args.size() != 4) {
                    throw new ValidationException("Usage: room available <YYYY-MM-DD> <YYYY-MM-DD> <guestCount>");
                }
                LocalDate checkIn = LocalDate.parse(args.get(1));
                LocalDate checkOut = LocalDate.parse(args.get(2));
                int guestCount = Integer.parseInt(args.get(3));
                printRooms(hotelService.findAvailableRooms(checkIn, checkOut, guestCount));
            }
            case "delete" -> {
                if (args.size() != 2) {
                    throw new ValidationException("Usage: room delete <roomId>");
                }
                int roomId = Integer.parseInt(args.get(1));
                hotelService.deleteRoom(roomId);
                out.println("Deleted room #" + roomId);
            }
            default -> throw new ValidationException("Unknown room subcommand: " + sub);
        }
    }

    @Command(
        name = "guest",
        usage = "guest <add|list|delete> ...",
        description = "Register, list, or remove hotel guests"
    )
    public void guest(List<String> args) {
        if (args.isEmpty()) {
            throw new ValidationException("Usage: guest add \"<fullName>\" <email> <phone> \"<city>\" | guest list | guest delete <id>");
        }
        String sub = args.get(0).toLowerCase(Locale.ROOT);
        switch (sub) {
            case "add" -> {
                if (args.size() != 5) {
                    throw new ValidationException("Usage: guest add \"<fullName>\" <email> <phone> \"<city>\"");
                }
                int nextId = hotelService.getAllGuests().stream().mapToInt(Guest::id).max().orElse(0) + 1;
                Guest candidate = new Guest(nextId, args.get(1), args.get(2), args.get(3), args.get(4));
                AnnotationValidator.validate(candidate);
                Guest created = hotelService.addGuest(candidate);
                out.printf("Registered guest #%d: %s (%s, %s)%n",
                        created.id(), created.fullName(), created.email(), created.city());
            }
            case "list" -> {
                List<Guest> guests = hotelService.getAllGuests();
                if (guests.isEmpty()) {
                    out.println("No guests registered.");
                    return;
                }
                out.printf("%-5s %-24s %-26s %-16s %-15s%n", "ID", "NAME", "EMAIL", "PHONE", "CITY");
                for (Guest g : guests) {
                    out.printf("%-5d %-24s %-26s %-16s %-15s%n",
                            g.id(), g.fullName(), g.email(), g.phone(), g.city());
                }
            }
            case "delete" -> {
                if (args.size() != 2) {
                    throw new ValidationException("Usage: guest delete <guestId>");
                }
                int guestId = Integer.parseInt(args.get(1));
                hotelService.deleteGuest(guestId);
                out.println("Deleted guest #" + guestId);
            }
            default -> throw new ValidationException("Unknown guest subcommand: " + sub);
        }
    }

    @Command(
        name = "reserve",
        usage = "reserve <guestId> <roomId> <checkIn> <checkOut> <guests>",
        description = "Create a new room reservation (dates: YYYY-MM-DD)"
    )
    public void reserve(List<String> args) {
        if (args.size() != 5) {
            throw new ValidationException("Usage: reserve <guestId> <roomId> <YYYY-MM-DD> <YYYY-MM-DD> <guestCount>");
        }
        int guestId = Integer.parseInt(args.get(0));
        int roomId = Integer.parseInt(args.get(1));
        LocalDate checkIn = LocalDate.parse(args.get(2));
        LocalDate checkOut = LocalDate.parse(args.get(3));
        int guestCount = Integer.parseInt(args.get(4));

        Reservation res = hotelService.createReservation(guestId, roomId, checkIn, checkOut, guestCount);
        out.printf("Reservation #%d CONFIRMED (guest=%d, room=%d, %s to %s, total=%s)%n",
                res.id(), res.guestId(), res.roomId(), res.checkIn(), res.checkOut(),
                formatMoney(res.totalPriceCents()));
    }

    @Command(
        name = "checkin",
        usage = "checkin <reservationId>",
        description = "Check in a confirmed reservation"
    )
    public void checkin(List<String> args) {
        if (args.size() != 1) {
            throw new ValidationException("Usage: checkin <reservationId>");
        }
        int id = Integer.parseInt(args.get(0));
        hotelService.checkIn(id);
        out.println("Checked in reservation #" + id);
    }

    @Command(
        name = "checkout",
        usage = "checkout <reservationId>",
        description = "Check out a checked-in reservation"
    )
    public void checkout(List<String> args) {
        if (args.size() != 1) {
            throw new ValidationException("Usage: checkout <reservationId>");
        }
        int id = Integer.parseInt(args.get(0));
        hotelService.checkOut(id);
        out.println("Checked out reservation #" + id);
    }

    @Command(
        name = "cancel",
        usage = "cancel <reservationId>",
        description = "Cancel a reservation"
    )
    public void cancel(List<String> args) {
        if (args.size() != 1) {
            throw new ValidationException("Usage: cancel <reservationId>");
        }
        int id = Integer.parseInt(args.get(0));
        hotelService.cancelReservation(id);
        out.println("Cancelled reservation #" + id);
    }

    @Command(
        name = "reservations",
        usage = "reservations [list]",
        description = "List all reservations"
    )
    public void reservations(List<String> args) {
        if (!args.isEmpty() && !"list".equalsIgnoreCase(args.get(0))) {
            throw new ValidationException("Usage: reservations [list]");
        }
        List<Reservation> list = hotelService.getAllReservations();
        if (list.isEmpty()) {
            out.println("No reservations found.");
            return;
        }
        out.printf("%-5s %-8s %-8s %-12s %-12s %-7s %-12s %-12s%n",
                "ID", "GUEST", "ROOM", "CHECK-IN", "CHECK-OUT", "GUESTS", "TOTAL", "STATUS");
        for (Reservation r : list) {
            out.printf("%-5d %-8d %-8d %-12s %-12s %-7d %-12s %-12s%n",
                    r.id(), r.guestId(), r.roomId(), r.checkIn(), r.checkOut(),
                    r.guestCount(), formatMoney(r.totalPriceCents()), r.status());
        }
    }

    @Command(
        name = "report",
        usage = "report <revenue|top-guests|occupancy|export> [csvPath]",
        description = "Generate Stream reports or export CSV"
    )
    public void report(List<String> args) {
        if (args.isEmpty()) {
            throw new ValidationException("Usage: report <revenue|top-guests|occupancy|export> [csvPath]");
        }
        String sub = args.get(0).toLowerCase(Locale.ROOT);
        switch (sub) {
            case "revenue" -> {
                Map<RoomType, Long> rev = reportService.revenueByRoomType();
                out.println("Revenue by Room Type:");
                for (RoomType type : RoomType.values()) {
                    out.printf("  %-10s : %s%n", type, formatMoney(rev.getOrDefault(type, 0L)));
                }
            }
            case "top-guests" -> {
                List<Guest> top = reportService.topGuestsTop5();
                if (top.isEmpty()) {
                    out.println("No guest revenue data yet.");
                    return;
                }
                out.println("Top 5 Guests:");
                for (int i = 0; i < top.size(); i++) {
                    Guest g = top.get(i);
                    out.printf("  %d. #%d %s (%s)%n", i + 1, g.id(), g.fullName(), g.email());
                }
            }
            case "occupancy" -> out.printf(Locale.US, "Today's Occupancy Rate: %.1f%%%n", reportService.occupancyToday());
            case "export" -> {
                if (args.size() != 2) {
                    throw new ValidationException("Usage: report export <targetPath.csv>");
                }
                Path target = Path.of(args.get(1));
                reportService.CVSexport(target);
                out.println("Exported report CSV to: " + target.toAbsolutePath());
            }
            default -> throw new ValidationException("Unknown report subcommand: " + sub);
        }
    }

    private void printRooms(List<Room> rooms) {
        if (rooms.isEmpty()) {
            out.println("No matching rooms found.");
            return;
        }
        out.printf("%-5s %-10s %-10s %-9s %-12s %-11s%n",
                "ID", "NUMBER", "TYPE", "CAPACITY", "RATE/NIGHT", "MAINT");
        for (Room r : rooms) {
            out.printf("%-5d %-10s %-10s %-9d %-12s %-11s%n",
                    r.id(), r.roomNumber(), r.type(), r.capacity(),
                    formatMoney(r.nightlyRateCents()), r.maintenance() ? "YES" : "NO");
        }
    }

    private static String formatMoney(long cents) {
        return String.format(Locale.US, "$%.2f", cents / 100.0);
    }
}