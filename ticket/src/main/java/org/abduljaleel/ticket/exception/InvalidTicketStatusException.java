package org.abduljaleel.ticket.exception;

public class InvalidTicketStatusException extends RuntimeException {
    public InvalidTicketStatusException() {
        super("This action is not allowed for the current ticket status.");
    }
}