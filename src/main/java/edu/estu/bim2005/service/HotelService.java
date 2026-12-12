package edu.estu.bim2005.service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import edu.estu.bim2005.model.Guest;
import edu.estu.bim2005.model.Reservation;
import edu.estu.bim2005.model.Room;

/**
 * HotelService
 */
public interface HotelService {
    Room addRoom(Room room);
    void deleteRoom(int roomId);
    Optional<Room> findRoomById(int roomId);//there can be no available room so we wrote optional
    List<Room> getAllRooms();
    List<Room> filterAndSortRooms(Predicate<Room> filter, Comparator<Room> sortOrder );

    Guest addGuest(Guest guest);
    void deleteGuest(int guestId);
    Optional<Guest> findGuestById(int guestId);
    List<Guest> getAllGuests();

    Reservation createReservation(int guestId, int roomId,LocalDate checkIn ,LocalDate checkOut ,int guestCount );
    void checkIn(int reservationId);
    void checkOut(int reservationId);
    void cancelReservation(int resevationId);
    Optional<Reservation> findReservationById(int reservationId);
    List<Reservation> getAllReservations();
    List<Room> findAvailableRooms(LocalDate checkIn, LocalDate checkOut, int guestCount);
}