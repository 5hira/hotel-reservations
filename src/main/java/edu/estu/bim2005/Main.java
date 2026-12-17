package edu.estu.bim2005;

import edu.estu.bim2005.cli.CliOptions;
import edu.estu.bim2005.cli.CommandDispatcher;
import edu.estu.bim2005.cli.HotelCommands;
import edu.estu.bim2005.cli.ReplShell;
import edu.estu.bim2005.exceptions.CliUsageException;
import edu.estu.bim2005.model.Guest;
import edu.estu.bim2005.model.Reservation;
import edu.estu.bim2005.model.Room;
import edu.estu.bim2005.repo.AutoSaver;
import edu.estu.bim2005.repo.Database;
import edu.estu.bim2005.repo.FileRepository;
import edu.estu.bim2005.repo.JdbcStorage;
import edu.estu.bim2005.repo.NoTransactionRunner;
import edu.estu.bim2005.repo.Repository;
import edu.estu.bim2005.repo.TransactionRunner;
import edu.estu.bim2005.service.HotelService;
import edu.estu.bim2005.service.ReportService;
import edu.estu.bim2005.service.impl.HotelServiceImpl;
import edu.estu.bim2005.service.impl.ReportServiceImpl;
import java.nio.file.Path;
import java.util.List;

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

        Path dataDir = options.dataDir();
        Repository<Room, Integer> roomRepo;
        Repository<Guest, Integer> guestRepo;
        Repository<Reservation, Integer> reservationRepo;
        TransactionRunner txRunner;
        AutoCloseable resourceToClose;

        if ("db".equals(options.storage())) {
            Database database = new Database(dataDir);
            roomRepo = JdbcStorage.rooms(database);
            guestRepo = JdbcStorage.guests(database);
            reservationRepo = JdbcStorage.reservations(database);
            txRunner = database;
            resourceToClose = database;
        } else {
            FileRepository<Room> fileRooms = new FileRepository<>(
                    dataDir.resolve("rooms.json"), Room.class, Room::id,
                    (r, id) -> new Room(id, r.roomNumber(), r.type(), r.capacity(),
                            r.nightlyRateCents(), r.maintenance()));
            FileRepository<Guest> fileGuests = new FileRepository<>(
                    dataDir.resolve("guests.json"), Guest.class, Guest::id,
                    (g, id) -> new Guest(id, g.fullName(), g.email(), g.phone(), g.city()));
            FileRepository<Reservation> fileReservations = new FileRepository<>(
                    dataDir.resolve("reservations.json"), Reservation.class, Reservation::id,
                    (res, id) -> new Reservation(id, res.roomId(), res.guestId(), res.checkIn(),
                            res.checkOut(), res.guestCount(), res.totalPriceCents(), res.status()));
            AutoSaver autoSaver = new AutoSaver(List.of(fileRooms, fileGuests, fileReservations), 5);
            autoSaver.start();
            roomRepo = fileRooms;
            guestRepo = fileGuests;
            reservationRepo = fileReservations;
            txRunner = new NoTransactionRunner();
            resourceToClose = autoSaver;
        }

        try {
            System.out.printf("Storage backend: %s (dataDir=%s)%n", options.storage(), dataDir);
            HotelService hotelService = new HotelServiceImpl(roomRepo, guestRepo, reservationRepo, txRunner);
            ReportService reportService = new ReportServiceImpl(roomRepo, guestRepo, reservationRepo);

            CommandDispatcher dispatcher = new CommandDispatcher();
            dispatcher.register(new HotelCommands(hotelService, reportService));

            new ReplShell(dispatcher).run();
        } finally {
            try {
                resourceToClose.close();
            } catch (Exception e) {
                System.err.println("Error closing storage: " + e.getMessage());
            }
        }
    }
}