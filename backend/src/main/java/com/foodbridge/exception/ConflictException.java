package com.foodbridge.exception;

/** The action is not allowed in the current state (for example, cancelling a reserved listing). */
public class ConflictException extends RuntimeException{
    public ConflictException(String message){
        super(message);
    }
}
