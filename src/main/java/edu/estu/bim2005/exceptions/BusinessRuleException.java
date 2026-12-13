package edu.estu.bim2005.exceptions;


/* hotel domain rule is violated
ex. overlapping dates, room under maintenance...etc
*/
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
    public BusinessRuleException(String message, Throwable cause) {
        super(message, cause);
    }
}
