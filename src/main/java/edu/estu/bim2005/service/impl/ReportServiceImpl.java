package edu.estu.bim2005.service.impl;

import edu.estu.bim2005.exceptions.StorageException;
import edu.estu.bim2005.exceptions.ValidationException;
import edu.estu.bim2005.model.Guest;
import edu.estu.bim2005.model.Reservation;
import edu.estu.bim2005.model.ReservationStatus;
import edu.estu.bim2005.model.Room;
import edu.estu.bim2005.model.RoomType;
import edu.estu.bim2005.repo.Repository;
import edu.estu.bim2005.service.ReportService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public class ReportServiceImpl implements ReportService {

    private final Supplier<Collection<Room>> roomsSupplier;
    private final Supplier<Collection<Guest>> guestsSupplier;
    private final Supplier<Collection<Reservation>> reservationsSupplier;
    private final Supplier<LocalDate> todaySupplier;

    public ReportServiceImpl(
            Map<Integer, Room> rooms,
            Map<Integer, Guest> guests,
            Map<Integer, Reservation> reservations) {
        this(rooms::values, guests::values, reservations::values, LocalDate::now);
    }

    public ReportServiceImpl(
            Repository<Room, Integer> roomRepo,
            Repository<Guest, Integer> guestRepo,
            Repository<Reservation, Integer> reservationRepo) {
        this(roomRepo::findAll, guestRepo::findAll, reservationRepo::findAll, LocalDate::now);
    }

    public ReportServiceImpl(
            Repository<Room, Integer> roomRepo,
            Repository<Guest, Integer> guestRepo,
            Repository<Reservation, Integer> reservationRepo,
            Supplier<LocalDate> todaySupplier) {
        this(roomRepo::findAll, guestRepo::findAll, reservationRepo::findAll, todaySupplier);
    }

    private ReportServiceImpl(
            Supplier<Collection<Room>> roomsSupplier,
            Supplier<Collection<Guest>> guestsSupplier,
            Supplier<Collection<Reservation>> reservationsSupplier,
            Supplier<LocalDate> todaySupplier) {
        this.roomsSupplier = roomsSupplier;
        this.guestsSupplier = guestsSupplier;
        this.reservationsSupplier = reservationsSupplier;
        this.todaySupplier = todaySupplier;
    }

    @Override
    public Map<RoomType, Long> revenueByRoomType() {
        Map<Integer, Room> roomById = roomsSupplier.get().stream()
                .collect(Collectors.toMap(Room::id, Function.identity(), (a, b) -> a));
        return reservationsSupplier.get().stream()
                .filter(r -> r.status() != ReservationStatus.CANCELLED)
                .filter(r -> roomById.containsKey(r.roomId()))
                .collect(Collectors.groupingBy(
                        r -> roomById.get(r.roomId()).type(),
                        Collectors.summingLong(Reservation::totalPriceCents)));
    }

    @Override
    public List<Guest> topGuestsTop5() {
        Map<Integer, Guest> guestById = guestsSupplier.get().stream()
                .collect(Collectors.toMap(Guest::id, Function.identity(), (a, b) -> a));
        return reservationsSupplier.get().stream()
                .filter(r -> r.status() != ReservationStatus.CANCELLED)
                .filter(r -> guestById.containsKey(r.guestId()))
                .collect(Collectors.groupingBy(
                        Reservation::guestId,
                        Collectors.summingLong(Reservation::totalPriceCents)))
                .entrySet().stream()
                .sorted(Map.Entry.<Integer, Long>comparingByValue().reversed())
                .limit(5)
                .map(entry -> guestById.get(entry.getKey()))
                .toList();
    }

    @Override
    public double occupancyToday() {
        Collection<Room> rooms = roomsSupplier.get();
        if (rooms.isEmpty()) {
            return 0.0;
        }
        LocalDate today = todaySupplier.get();
        long occupiedRooms = reservationsSupplier.get().stream()
                .filter(r -> r.status() != ReservationStatus.CANCELLED
                        && r.status() != ReservationStatus.CHECKED_OUT)
                .filter(r -> !today.isBefore(r.checkIn()) && today.isBefore(r.checkOut()))
                .map(Reservation::roomId)
                .distinct()
                .count();
        return (double) occupiedRooms / rooms.size();
    }

    @Override
    public void CVSexport(Path targetPath) {
        if (targetPath == null) {
            throw new ValidationException("Target path is null.");
        }
        List<String> lines = new ArrayList<>();
        lines.add("reservationsId, roomId, guestId, checkIn, checkOut, guestCount, totalPriceCents, status");

        for (Reservation r : reservationsSupplier.get()) {
            lines.add(String.join(",",
                    String.valueOf(r.id()),
                    String.valueOf(r.roomId()),
                    String.valueOf(r.guestId()),
                    String.valueOf(r.checkIn()),
                    String.valueOf(r.checkOut()),
                    String.valueOf(r.guestCount()),
                    String.valueOf(r.totalPriceCents()),
                    String.valueOf(r.status())));
        }

        Path temp = null;
        try {
            Path dir = targetPath.toAbsolutePath().getParent();
            Files.createDirectories(dir);
            temp = Files.createTempFile(dir, targetPath.getFileName() + "-", ".tmp");
            Files.write(temp, lines, StandardCharsets.UTF_8);
            try {
                Files.move(temp, targetPath, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }
            temp = null;
        } catch (IOException e) {
            throw new StorageException("CSV export failed: " + targetPath, e);
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                }
            }
        }
    }
}