package edu.estu.bim2005.exceptions;


/* when input values/field constraints are invalid
* ex, blank guest name, checkout date before check-in date,
* negative price... etc */


public class ValidationException extends RuntimeException {
    public ValidationException(String message) {
        super(message);
    }
    public ValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
