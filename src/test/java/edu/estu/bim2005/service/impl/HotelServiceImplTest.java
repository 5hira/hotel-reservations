package edu.estu.bim2005.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import edu.estu.bim2005.exceptions.BusinessRuleException;
import edu.estu.bim2005.exceptions.ValidationException;
import edu.estu.bim2005.model.Guest;
import edu.estu.bim2005.model.Reservation;
import edu.estu.bim2005.model.ReservationStatus;
import edu.estu.bim2005.model.Room;
import edu.estu.bim2005.model.RoomType;

public class HotelServiceImplTest {
    private  HotelServiceImpl hotelService;
    @BeforeEach
    void setUp(){
    hotelService = new HotelServiceImpl();
    }
    
    @Test
    void addRoom(){
    Room room  = new Room(1, "101",RoomType.DELUXE, 2, 1000L,false );
    Room saved = hotelService.addRoom(room);
    assertEquals(room, saved);
    }

    @Test
    void addGuest(){
    Guest guest = new Guest(2, "Bejan", "ilonnn@gmail.com", "538 000 00 00", "eskişehir");
    Guest saved = hotelService.addGuest(guest);
    assertEquals(guest, saved);
   }

   @Test
   void createReservation(){
    Room room = new Room(1, "101", RoomType.DELUXE, 2, 10000L, false);
    hotelService.addRoom(room);

    Guest guest = new Guest(1, "Bejan", "ilonnn@gmail.com", "538 000 00 00", "eskişehir");
    hotelService.addGuest(guest);

    Reservation reservation = new Reservation(1, 1, 1, LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 17), 2, 60000L, ReservationStatus.CONFIRMED);
    Reservation saved = hotelService.createReservation(1,
    1,
    LocalDate.of(2026, 9, 11),
    LocalDate.of(2026, 9, 17),
    2);
    assertEquals(reservation, saved);
    }

   @Test
   void findRoomById(){
    Room room = new Room(1, "101", RoomType.DELUXE, 2, 1000L, false);
    hotelService.addRoom(room);
    Optional<Room> found = hotelService.findRoomById(1);
    assertTrue(found.isPresent());
    assertEquals(room, found.get());
   }
                           
   @Test
   void findGuestById(){
    Guest guest = new Guest(1, "Bejan", "ilonnn@gmial.com", "538 000 00 00", "eskişehir");
    hotelService.addGuest(guest);
    Optional<Guest> found = hotelService.findGuestById(1);
    assertTrue(found.isPresent());                     
    assertEquals(guest, found.get());
   }

   @Test
   void findReservationById(){
    Guest guest = new Guest(1, "Bejan", "bejann@gmail.com", "538 000 00 00", "eskişehir");
    hotelService.addGuest(guest);
    Room room = new Room(1, "101", RoomType.DELUXE, 3, 10000, false);
    hotelService.addRoom(room);

    Reservation created = hotelService.createReservation(1, 1,LocalDate.of(2026, 9, 11),LocalDate.of(2026, 9, 17), 2);
    Optional<Reservation> found = hotelService.findReservationById(1);
    assertTrue(found.isPresent());
    assertEquals(created, found.get());

    }

   @Test
   void getAllRooms(){
    Room room1 = new Room(1, "101", RoomType.DELUXE, 3, 20000L, false);
    Room room2 = new Room(2, "102", RoomType.STANDARD, 2, 10000L, true);
    hotelService.addRoom(room2);
    hotelService.addRoom(room1);
    List<Room> rooms = hotelService.getAllRooms();    
    assertEquals(2, rooms.size());
    assertTrue(rooms.contains(room2));
   }

   @Test
   void getAllGuests(){
    Guest guest1 = new Guest(1, "bejan", "bejann@gmail.com", "538 000 00 00", "eskişehir");
    Guest guest2 = new Guest(2, "ilon", "ilonn@gmail.com", "530 000 00 00", "istanbul");
    hotelService.addGuest(guest1);
    hotelService.addGuest(guest2);
    List<Guest> guests = hotelService.getAllGuests();
    assertEquals(2, guests.size());
    assertTrue(guests.contains(guest1));
    assertTrue(guests.contains(guest2));
   }

   @Test
   void cancelReservation(){
    Room room = new Room(1, "101", RoomType.STANDARD, 3, 10000, false);
    hotelService.addRoom(room);
    Guest guest = new Guest(1, "Bejan", "bejann@gmail.com", "538 000 00 00", "eskişehir");
    hotelService.addGuest(guest);

    Reservation created = hotelService.createReservation(1, 1, LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 17), 3);
    
    Optional<Reservation>found = hotelService.findReservationById(created.id());
    assertEquals(ReservationStatus.CONFIRMED, found.get().status());

    assertThrows(BusinessRuleException.class, () -> {
        hotelService.cancelReservation(999);
    });
    }

    @Test
    void cancelAlreadyCancelledReservation(){
    Room room = new Room(1, "101", RoomType.STANDARD, 3, 10000, false);
    hotelService.addRoom(room);
    Guest guest = new Guest(1, "Bejan", "bejann@gmail.com", "538 000 00 00", "eskişehir");
    hotelService.addGuest(guest);

    Reservation created = hotelService.createReservation(1, 1, LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 17), 3);
    hotelService.cancelReservation(created.id());

    assertThrows(BusinessRuleException.class, () -> {
        hotelService.cancelReservation(created.id());
    });
    }

    @Test
    void cancelNonExistentReservation(){
    assertThrows(BusinessRuleException.class, () -> {
        hotelService.cancelReservation(999);
    });    
    }

    @Test
    void roomIsAvailableAfterCancellation(){
    Room room = new Room(1, "101", RoomType.STANDARD, 3, 10000, false);
    hotelService.addRoom(room);
    Guest guest = new Guest(1, "Bejan", "bejann@gmail.com", "538 000 00 00", "eskişehir");
    hotelService.addGuest(guest);
    Guest guest2 = new Guest(2, "Bejan", "bejann@gmail.com", "538 000 00 00", "eskişehir");
    hotelService.addGuest(guest2);

    Reservation createdFirst = hotelService.createReservation(1, 1, LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 17), 3);
    hotelService.cancelReservation(createdFirst.id());

    Reservation secondCreated = hotelService.createReservation(2, 1, LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 17), 3);
    //we created second resrvation to another person but also we could make it forthe same person too.
    assertNotNull(secondCreated);
    assertEquals(ReservationStatus.CONFIRMED, secondCreated.status());
    }

    @Test
    void createOverlappingReservation(){
    Room room = new Room(1, "101", RoomType.STANDARD, 3, 10000, false);
    hotelService.addRoom(room);
    Guest guest = new Guest(1, "Bejan", "bejann@gmail.com", "538 000 00 00", "eskişehir");
    hotelService.addGuest(guest);

    hotelService.createReservation(1, 1, LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 17), 3);
    assertThrows(BusinessRuleException.class, () -> {
       hotelService.createReservation(2, 1, LocalDate.of(2026, 9, 15), LocalDate.of(2026, 9, 20), 3);}
                                        //we can do it with same guestId.
    );
    }

    @Test
    void createReservationWithInvalidDates(){
    Room room = new Room(1, "101", RoomType.STANDARD, 3, 10000, false);
    hotelService.addRoom(room);
    Guest guest = new Guest(1, "Bejan", "bejann@gmail.com", "538 000 00 00", "eskişehir");
    hotelService.addGuest(guest);

    assertThrows(ValidationException.class, () -> {
        hotelService.createReservation(1, 1, LocalDate.of(2026, 9, 17), LocalDate.of(2026, 9, 11), 3);
    });
    }
    
    @Test
    void createReservationExceedingCapacity(){
    Room room = new Room(1, "101", RoomType.STANDARD, 3, 10000, false);
    hotelService.addRoom(room);
    Guest guest = new Guest(1, "Bejan", "bejann@gmail.com", "538 000 00 00", "eskişehir");
    hotelService.addGuest(guest);
    
    assertThrows(BusinessRuleException.class, () -> {
        hotelService.createReservation(1, 1, LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 17), 5);
    });
    }

    @Test
    void roomUnderMaintenanceThrowsException(){
    Room room = new Room(1, "101", RoomType.STANDARD, 3, 10000, true);
    hotelService.addRoom(room);
    Guest guest = new Guest(1, "Bejan", "bejann@gmail.com", "538 000 00 00", "eskişehir");
    hotelService.addGuest(guest);

    assertThrows(IllegalArgumentException.class, () -> {
        hotelService.createReservation(1, 1, LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 17), 3);
    });
    }

    @Test
    void createReservationWithNonExistentRoom(){
    Guest guest = new Guest(1, "Bejan", "bejann@gmail.com", "538 000 00 00", "eskişehir");
    hotelService.addGuest(guest);

    assertThrows(BusinessRuleException.class, () -> {
        hotelService.createReservation(1,1 , LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 17), 3);
    });
    }

    @Test
    void createReservationWithNonExistentGuest(){
    Room room = new Room(1, "101", RoomType.STANDARD, 3, 10000, true);
    hotelService.addRoom(room);
    
    assertThrows(IllegalArgumentException.class, () -> {
        hotelService.createReservation(1, 1, LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 17), 3);
    });
    }

    @Test
    void findNonExistentRoomById(){
    Optional<Room> found = hotelService.findRoomById(999);
    assertTrue(found.isEmpty());
    }

    @Test
    void findNonExistentGuestById(){
    Optional<Guest> found = hotelService.findGuestById(999);
    assertTrue(found.isEmpty());
    }
}
