package com.restaurant.controller;

import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BaseControllerTest {

    @Test
    void recognizesClientDisconnectsIncludingWrappedCauses() {
        assertTrue(BaseController.isClientDisconnect(new IOException("Broken pipe")));
        assertTrue(BaseController.isClientDisconnect(
                new RuntimeException("Request failed", new IOException("Connection reset by peer"))));
        assertTrue(BaseController.isClientDisconnect(new IOException("Stream closed")));
        assertFalse(BaseController.isClientDisconnect(new IOException("Disk I/O failure")));
    }
}
