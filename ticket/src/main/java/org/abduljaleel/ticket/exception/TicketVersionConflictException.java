package org.abduljaleel.ticket.exception;

public class TicketVersionConflictException extends RuntimeException {
    public TicketVersionConflictException() {
        super("This ticket was changed by another user. Refresh it and try again.");
    }
}