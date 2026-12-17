package edu.estu.bim2005.service.impl;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

import edu.estu.bim2005.exceptions.BusinessRuleException;
import edu.estu.bim2005.exceptions.ValidationException;
import edu.estu.bim2005.model.Guest;
import edu.estu.bim2005.model.Reservation;
import edu.estu.bim2005.model.ReservationStatus;
import edu.estu.bim2005.model.Room;
import edu.estu.bim2005.service.HotelService;

public class HotelServiceImpl implements HotelService {
    private final HashMap<Integer, Room> rooms = new HashMap<>();
    private final HashMap<Integer, Guest> guests = new HashMap<>();
    private final HashMap<Integer, Reservation> reservations = new HashMap<>();
    private int nextReservationId = 1;
    
    @Override
    public Room addRoom(Room room) {
        if(room == null) {
            throw new ValidationException("Room can not be null" );
        } 
        
        if(rooms.containsKey(room.id())){
            throw new BusinessRuleException("Room alredy exist with id: " + room.id() );
        }
        
        rooms.put(room.id(), room);
        return room;
    }

    @Override
    public void deleteRoom(int roomId) {
        if(!rooms.containsKey(roomId)){
            throw new BusinessRuleException("Room not found: " + roomId);
        }
        for (Reservation r : reservations.values()) {
            if(r.roomId() == roomId && r.status() == ReservationStatus.CONFIRMED || r.status() == ReservationStatus.CHECKED_IN){
                throw new BusinessRuleException("Cannot delete room with active reservations.");    
            }
        }
        rooms.remove(roomId);
    }

    @Override
    public Optional<Room> findRoomById(int roomId) {
        return Optional.ofNullable(rooms.get(roomId));
    }

    @Override
    public List<Room> getAllRooms() {
        return new ArrayList<>(rooms.values());
    }

    @Override
    public List<Room> filterAndSortRooms(Predicate<Room> filter, Comparator<Room> sortOrder) {
        Stream<Room> stream = rooms.values().stream();
        if(filter != null){
            stream = stream.filter(filter);
        }
        if(sortOrder != null){
            stream = stream.sorted(sortOrder);
        }
        return stream.toList();
    }

    @Override
    public Guest addGuest(Guest guest) {
        if(guest == null){
            throw new  ValidationException("Guest can not be null");
        }
        if(guests.containsKey(guest.id())){
            throw new  BusinessRuleException("Guest already exist with id: " + guest.id());
        }
        guests.put(guest.id(), guest);
        return guest;
    }

    @Override
    public void deleteGuest(int guestId) {
        if(!guests.containsKey(guestId)){
            throw new BusinessRuleException("Guest not found: " + guestId);
        }
        for (Reservation r : reservations.values()) {
            if(r.guestId() == guestId && r.status() == ReservationStatus.CONFIRMED || r.status() == ReservationStatus.CHECKED_IN){
                throw new BusinessRuleException("Cannot delete guest with active reservations.");
            }
        }
        guests.remove(guestId);
    }

    @Override
    public Optional<Guest> findGuestById(int guestId) {
        return Optional.ofNullable(guests.get(guestId));
    }

    @Override
    public List<Guest> getAllGuests() {
        return new ArrayList<>(guests.values());
    }

    @Override
    public Reservation createReservation(int guestId, int roomId, LocalDate checkIn, LocalDate checkOut,
            int guestCount) {

        if(checkIn == null || checkOut == null || !checkOut.isAfter(checkIn) || guestCount <= 0){
            throw new ValidationException("Invalid reservation dates or guest count");
        }

        Room room = rooms.get(roomId);

        if(room == null ){
            throw new BusinessRuleException("Room not found: " + roomId);
        }
        if(!guests.containsKey(guestId)){
            throw new BusinessRuleException("Guest not found: " + guestId);
        }
        if(guestCount > room.capacity()){
            throw new BusinessRuleException("Guest count is more than room capacity: " + guestCount + " > " + room.capacity());
        }
        for (Reservation r : reservations.values()) {
            if(r.roomId() == roomId && (r.status() == ReservationStatus.CONFIRMED || r.status() == ReservationStatus.CHECKED_IN)){
                if(checkIn.isBefore(r.checkOut()) && checkOut.isAfter(r.checkIn())) {
                    throw new BusinessRuleException("Room is already booked for these dates.");
                }
            }
        }
        
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        long totalPriceCents = nights * room.nightlyRateCents();
            Reservation reservation = new Reservation(
            nextReservationId++,
            roomId,
            guestId,
            checkIn,
            checkOut,
            guestCount,
            totalPriceCents,
            ReservationStatus.CONFIRMED);
        reservations.put(reservation.id(), reservation);
        
        return reservation ;
    }
    
    @Override
    public void checkIn(int reservationId) {
        Reservation r = reservations.get(reservationId);
        if(r == null){
            throw new BusinessRuleException("Reservation not found: " + reservationId);
        }
        if(r.status() != ReservationStatus.CONFIRMED){
            throw new BusinessRuleException("Only CONFIRMED reservations can be checked-in");
        }
        Reservation checkedIn = new Reservation(
            r.id(), 
            r.roomId(), 
            r.guestId(), 
            r.checkIn(), 
            r.checkOut(), 
            r.guestCount(), 
            r.totalPriceCents(), 
            ReservationStatus.CHECKED_IN);
            reservations.put(reservationId, checkedIn);
    }

    @Override
    public void checkOut(int reservationId) {
        Reservation r = reservations.get(reservationId);
        if(r == null){
            throw new BusinessRuleException("Reservation not found: " + reservationId);
        }
        if (r.status() != ReservationStatus.CHECKED_IN) {
            throw new BusinessRuleException("Only CHECKED_IN reservations can be checked out.");
        }
        Reservation checkedOut  = new Reservation(
            r.id(), 
            r.roomId(), 
            r.guestId(), 
            r.checkIn(), 
            r.checkOut(), 
            r.guestCount(), 
            r.totalPriceCents(),
            ReservationStatus.CHECKED_OUT);
            reservations.put(reservationId, checkedOut);     
    }

    @Override
    public void cancelReservation(int resevationId) {
        Reservation existing = reservations.get(resevationId);
        if(existing == null){
            throw new BusinessRuleException("There is no such reservation ID");
        }
        if(existing.status() != ReservationStatus.CONFIRMED){
            throw new BusinessRuleException("Only CONFIRMED reservations can be cancelled."); 
        }
        Reservation cancelled = new Reservation(
            existing.id(), 
            existing.roomId(), 
            existing.guestId(), 
            existing.checkIn(), 
            existing.checkOut(), 
            existing.guestCount(), 
            existing.totalPriceCents(), 
            ReservationStatus.CANCELLED);

            reservations.put(resevationId , cancelled);
        }
        

    @Override
    public Optional<Reservation> findReservationById(int reservationId) {
        return Optional.ofNullable(reservations.get(reservationId));
    }

    @Override
    public List<Reservation> getAllReservations() {
        return new ArrayList<>(reservations.values());
    }

    @Override
    public List<Room> findAvailableRooms(LocalDate checkIn, LocalDate checkOut, int guestCount) {
        if(checkIn== null || checkOut == null || !checkOut.isAfter(checkIn) ){
            throw new ValidationException("Invalid check-in or check-out dates.");
        }
        if(guestCount <= 0){
            throw new ValidationException("Guest count must be grater than zero.");
        }
        return rooms.values().stream()
        .filter(room -> room.capacity() >= guestCount)
        .filter(room -> isRoomAvailable(room.id(), checkIn, checkOut))
        .toList();
    }

    private boolean isRoomAvailable(int roomId, LocalDate checkIn, LocalDate checkOut ){
        return reservations.values().stream().noneMatch(r -> r.roomId() == roomId
            && (r.status() == ReservationStatus.CONFIRMED || r.status() == ReservationStatus.CHECKED_IN)
            && (checkIn.isBefore(r.checkOut()) 
            && checkOut.isAfter(r.checkIn())));
    }
}
