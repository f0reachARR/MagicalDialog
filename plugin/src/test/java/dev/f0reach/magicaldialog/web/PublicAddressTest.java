package dev.f0reach.magicaldialog.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

final class PublicAddressTest {
    @Test
    void hostIgnoresTrailingConnectionMetadata() {
        assertEquals("play.example.com", PublicAddress.host("play.example.com"));
        assertEquals("play.example.com", PublicAddress.host("play.example.com."));
        assertEquals("localhost", PublicAddress.host("localhost?_o=127.0.0.1%3A25599"));
        assertEquals("play.example.com", PublicAddress.host("play.example.com\0FML3\0"));
        assertEquals("192.168.0.2", PublicAddress.host("192.168.0.2"));
        assertEquals("[2001:db8::1]", PublicAddress.host("2001:db8::1"));
        assertEquals("[::1]", PublicAddress.host("[::1]"));
        assertEquals("127.0.0.1", PublicAddress.host(""));
        assertEquals("127.0.0.1", PublicAddress.host("/evil"));
    }
}
