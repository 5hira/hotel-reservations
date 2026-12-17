package edu.estu.bim2005.service.impl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import edu.estu.bim2005.exceptions.ValidationException;
import edu.estu.bim2005.model.Guest;
import edu.estu.bim2005.model.Reservation;
import edu.estu.bim2005.model.ReservationStatus;
import edu.estu.bim2005.model.Room;
import edu.estu.bim2005.model.RoomType;
import edu.estu.bim2005.service.ReportService;

public class ReportServiceImpl implements ReportService {

    private final Map<Integer, Room> rooms;
    private final Map<Integer, Guest> guests;
    private final Map<Integer, Reservation> reservations;

    public ReportServiceImpl(Map<Integer, Room> rooms,// contructor method
                         Map<Integer, Guest> guests,
                         Map<Integer, Reservation> reservations) {
    this.rooms = rooms;
    this.guests = guests;
    this.reservations = reservations;
}

    @Override
    public Map<RoomType, Long> revenueByRoomType() {
        return reservations.values().stream()
                .filter(r -> r.status() != ReservationStatus.CANCELLED)
                .filter(r -> rooms.containsKey(r.roomId()))
                .collect(Collectors.groupingBy(
                        r -> rooms.get(r.roomId()).type(),
                        Collectors.summingLong(Reservation::totalPriceCents)
                ));
    }

    @Override
    public List<Guest> topGuestsTop5() {
        return reservations.values().stream()
        .filter(r -> r.status() != ReservationStatus.CANCELLED)
        .filter(r -> guests.containsKey(r.guestId()))
        .collect(Collectors.groupingBy(Reservation::guestId,
        Collectors.summingLong(Reservation::totalPriceCents)))
        .entrySet().stream().sorted(Map.Entry.<Integer, Long>comparingByValue().reversed()).limit(5)
        .map(entry -> guests.get(entry.getKey()))
        .toList();
    }   

    @Override
    public double occupancyToday() {
        if(rooms.isEmpty()){
            return 0.0;
        }
        LocalDate today = LocalDate.now();
        long occupiedRooms = reservations.values().stream()
        .filter(r -> r.status() != ReservationStatus.CANCELLED && r.status() != ReservationStatus.CHECKED_OUT)
        .filter(r -> !today.isBefore(r.checkIn()) && today.isBefore(r.checkOut()))
        .map(Reservation::roomId).distinct().count();
        return (double) occupiedRooms / rooms.size();
    }

    @Override
    public void CVSexport(Path targetPath) {
        if(targetPath == null){
            throw new ValidationException("Target path is null.");
        }
        List<String> cvsList = new ArrayList<>();
        cvsList.add("reservationsId, roomId, guestId, checkIn, checkOut, guestCount, totalPriceCents, status");

        for(Reservation r : reservations.values()){
            String line = String.join(",",
            String.valueOf(r.id()),
            String.valueOf(r.roomId()),
            String.valueOf(r.guestId()),
            String.valueOf(r.checkIn()),
            String.valueOf(r.checkOut()),
            String.valueOf(r.guestCount()),
            String.valueOf(r.totalPriceCents()),
            String.valueOf(r.status())
        );
        cvsList.add(line);
        }   
        try {
            if (targetPath.getParent() != null) {
                Files.createDirectories(targetPath.getParent());
            }   
            Files.write(targetPath, cvsList);
        } catch (IOException e) {
            throw new RuntimeException("CSV export failed: " + targetPath, e);
        }        
    }
}