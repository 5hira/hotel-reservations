package edu.estu.bim2005.annotation;

import edu.estu.bim2005.exceptions.ValidationException;
import edu.estu.bim2005.model.Guest;
import edu.estu.bim2005.model.Room;
import edu.estu.bim2005.model.RoomType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AnnotationValidatorTest {

    @Test
    void acceptsValidRoomAndGuest() {
        Room validRoom = new Room(1, "101", RoomType.DELUXE, 2, 15000, false);
        Guest validGuest = new Guest(1, "Hiranur Ersoy", "hira@estu.edu.tr", "5551234567", "Eskisehir");

        assertDoesNotThrow(() -> AnnotationValidator.validate(validRoom));
        assertDoesNotThrow(() -> AnnotationValidator.validate(validGuest));
    }

    @Test
    void rejectsBlankAnnotatedFields() {
        Guest blankName = new Guest(1, "   ", "hira@estu.edu.tr", "5551234567", "Eskisehir");
        Room blankRoomNum = new Room(1, "", RoomType.STANDARD, 2, 10000, false);

        assertThrows(ValidationException.class, () -> AnnotationValidator.validate(blankName));
        assertThrows(ValidationException.class, () -> AnnotationValidator.validate(blankRoomNum));
    }

    @Test
    void rejectsOutOfRangeNumericFields() {
        Room zeroCapacity = new Room(1, "102", RoomType.STANDARD, 0, 10000, false);
        Room tooExpensive = new Room(1, "103", RoomType.SUITE, 4, 600_000, false);

        assertThrows(ValidationException.class, () -> AnnotationValidator.validate(zeroCapacity));
        assertThrows(ValidationException.class, () -> AnnotationValidator.validate(tooExpensive));
    }
}