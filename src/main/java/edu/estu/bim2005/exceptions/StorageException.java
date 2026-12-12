package edu.estu.bim2005.exceptions;


/* when file IO, serialization, ATOMIC_MOVE,
* JDBC ops fail (reading or writing data) */


public class StorageException extends RuntimeException{
    public StorageException(String message){
        super(message);
    }
    public StorageException(String message,Throwable cause){
        super(message,cause);
    }
}
