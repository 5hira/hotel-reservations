package edu.estu.bim2005;

import edu.estu.bim2005.cli.CliOptions;
import edu.estu.bim2005.cli.CommandDispatcher;
import edu.estu.bim2005.cli.HotelCommands;
import edu.estu.bim2005.cli.ReplShell;
import edu.estu.bim2005.exceptions.CliUsageException;
import edu.estu.bim2005.exceptions.StorageException;
import edu.estu.bim2005.model.Guest;
import edu.estu.bim2005.model.Reservation;
import edu.estu.bim2005.model.ReservationStatus;
import edu.estu.bim2005.model.Room;
import edu.estu.bim2005.model.RoomType;
import edu.estu.bim2005.repo.AutoSaver;
import edu.estu.bim2005.repo.FileRepository;
import edu.estu.bim2005.service.HotelService;
import edu.estu.bim2005.service.ReportService;
import edu.estu.bim2005.service.impl.HotelServiceImpl;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class Main {
    public static void main(String[] args) {
        CliOptions options;
        try {
            options = CliOptions.parse(args);
        } catch (CliUsageException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(2);
            return;
        }

        if (options.help()) {
            System.out.print(CliOptions.helpText());
            System.exit(0);
            return;
        }

        if (options.version()) {
            System.out.println(CliOptions.versionText());
            System.exit(0);
            return;
        }

        if ("db".equals(options.storage())) {
            System.err.println("Error: SQLite JDBC backend (--storage db) is pending merge from feat/storage-jdbc. Use --storage file for now.");
            System.exit(2);
            return;
        }

        Path dataDir = options.dataDir();
        FileRepository<Room> roomRepo = new FileRepository<>(
                dataDir.resolve("rooms.json"), Room.class, Room::id,
                (r, id) -> new Room(id, r.roomNumber(), r.type(), r.capacity(), r.nightlyRateCents(), r.maintenance()));
        FileRepository<Guest> guestRepo = new FileRepository<>(
                dataDir.resolve("guests.json"), Guest.class, Guest::id,
                (g, id) -> new Guest(id, g.fullName(), g.email(), g.phone(), g.city()));
        FileRepository<Reservation> reservationRepo = new FileRepository<>(
                dataDir.resolve("reservations.json"), Reservation.class, Reservation::id,
                (res, id) -> new Reservation(id, res.roomId(), res.guestId(), res.checkIn(), res.checkOut(),
                        res.guestCount(), res.totalPriceCents(), res.status()));

        AutoSaver autoSaver = new AutoSaver(List.of(roomRepo, guestRepo, reservationRepo), 5);
        autoSaver.start();

        try {
            HotelService hotelService = new HotelServiceImpl();
            ReportService reportService = createDefaultReportService(hotelService);

            CommandDispatcher dispatcher = new CommandDispatcher();
            dispatcher.register(new HotelCommands(hotelService, reportService));

            new ReplShell(dispatcher).run();
        } finally {
            autoSaver.close();
        }
    }

    private static ReportService createDefaultReportService(HotelService hotelService) {
        return new ReportService() {
            @Override
            public Map<RoomType, Long> revenueByRoomType() {
                Map<Integer, RoomType> roomTypes = hotelService.getAllRooms().stream()
                        .collect(Collectors.toMap(Room::id, Room::type));
                Map<RoomType, Long> totals = new EnumMap<>(RoomType.class);
                for (RoomType type : RoomType.values()) {
                    totals.put(type, 0L);
                }
                hotelService.getAllReservations().stream()
                        .filter(r -> r.status() != ReservationStatus.CANCELLED)
                        .forEach(r -> {
                            RoomType type = roomTypes.get(r.roomId());
                            if (type != null) {
                                totals.merge(type, r.totalPriceCents(), Long::sum);
                            }
                        });
                return totals;
            }

            @Override
            public List<Guest> topGuestsTop5() {
                Map<Integer, Long> spendByGuest = hotelService.getAllReservations().stream()
                        .filter(r -> r.status() != ReservationStatus.CANCELLED)
                        .collect(Collectors.groupingBy(
                                Reservation::guestId,
                                Collectors.summingLong(Reservation::totalPriceCents)));
                Map<Integer, Guest> guestById = hotelService.getAllGuests().stream()
                        .collect(Collectors.toMap(Guest::id, Function.identity()));
                return spendByGuest.entrySet().stream()
                        .sorted(Map.Entry.<Integer, Long>comparingByValue(Comparator.reverseOrder()))
                        .limit(5)
                        .map(e -> guestById.get(e.getKey()))
                        .filter(g -> g != null)
                        .toList();
            }

            @Override
            public double occupancyToday() {
                List<Room> rooms = hotelService.getAllRooms();
                if (rooms.isEmpty()) {
                    return 0.0;
                }
                LocalDate today = LocalDate.now();
                long occupied = hotelService.getAllReservations().stream()
                        .filter(r -> r.status() == ReservationStatus.CHECKED_IN
                                || (r.status() == ReservationStatus.CONFIRMED
                                    && !today.isBefore(r.checkIn()) && today.isBefore(r.checkOut())))
                        .map(Reservation::roomId)
                        .distinct()
                        .count();
                return (occupied * 100.0) / rooms.size();
            }

            @Override
            public void CVSexport(Path targetPath) {
                try {
                    if (targetPath.getParent() != null) {
                        Files.createDirectories(targetPath.getParent());
                    }
                    List<String> lines = new java.util.ArrayList<>();
                    lines.add("id,guestId,roomId,checkIn,checkOut,guestCount,totalPriceCents,status");
                    for (Reservation r : hotelService.getAllReservations()) {
                        lines.add(String.format("%d,%d,%d,%s,%s,%d,%d,%s",
                                r.id(), r.guestId(), r.roomId(), r.checkIn(), r.checkOut(),
                                r.guestCount(), r.totalPriceCents(), r.status()));
                    }
                    Files.write(targetPath, lines, StandardCharsets.UTF_8);
                } catch (IOException e) {
                    throw new StorageException("Failed to export CSV to " + targetPath, e);
                }
            }
        };
    }
}