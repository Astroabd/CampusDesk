package org.abduljaleel.knowledge.exception;

public class GuideVersionConflictException extends RuntimeException {
    public GuideVersionConflictException() {
        super("The guide has changed. Refresh and try again.");
    }
}
