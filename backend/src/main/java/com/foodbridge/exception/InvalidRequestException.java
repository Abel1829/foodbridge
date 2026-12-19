package com.foodbridge.exception;

/** A rule that cannot be written as a simple field annotation. Names the field so the client can show it. */
public class InvalidRequestException extends RuntimeException{
    private final String field;

    public InvalidRequestException(String field, String message){
        super(message);
        this.field = field;
    }

    public String getField(){
        return field;
    }
}
