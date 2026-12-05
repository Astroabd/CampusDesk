package org.abduljaleel.knowledge.exception;

public class GuideNotFoundException extends RuntimeException {
    public GuideNotFoundException() {
        super("Guide not found.");
    }
}
