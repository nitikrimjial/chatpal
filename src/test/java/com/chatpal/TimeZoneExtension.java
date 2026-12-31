package com.chatpal;

import java.util.TimeZone;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/** Runs a test class as if the server were in India, so time zone mistakes show up on any machine. */
public class TimeZoneExtension implements BeforeAllCallback, AfterAllCallback {

    private TimeZone original;

    @Override
    public void beforeAll(ExtensionContext context) {
        original = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
    }

    @Override
    public void afterAll(ExtensionContext context) {
        TimeZone.setDefault(original);
    }
}
