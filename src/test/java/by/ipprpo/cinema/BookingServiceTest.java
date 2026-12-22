package by.ipprpo.cinema;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookingServiceTest {

    @Test
    void rejectsSeatsOutsideHallAndDuplicateReservations() {
        Session hall = new Session(1, new Movie(1, "Interstellar"), 3);
        BookingService bookings = new BookingService(Duration.ofMinutes(2), null);

        bookings.reserve(hall, 3);

        assertThrows(IllegalArgumentException.class, () -> bookings.reserve(hall, 4));
        assertThrows(IllegalArgumentException.class, () -> bookings.reserve(hall, 0));
        assertThrows(IllegalStateException.class, () -> bookings.reserve(hall, 3));
    }

    @Test
    void releasesSeatAtConfiguredExpiry() {
        AdjustableClock clock = new AdjustableClock(Instant.parse("2026-01-01T10:00:00Z"));
        Session hall = new Session(1, new Movie(1, "Interstellar"), 3, clock);
        BookingService bookings = new BookingService(Duration.ofMinutes(5), null);

        Instant expiry = bookings.reserve(hall, 1);
        assertEquals(Instant.parse("2026-01-01T10:05:00Z"), expiry);

        clock.now = expiry.minusSeconds(1);
        assertFalse(hall.isSeatAvailable(1));
        clock.now = expiry;
        assertTrue(hall.isSeatAvailable(1));
        assertEquals(expiry.plusSeconds(300), bookings.reserve(hall, 1));
    }

    @Test
    void cancelsOnlyWithMatchingKey() {
        Session hall = new Session(1, new Movie(1, "Interstellar"), 3);
        String testKey = UUID.randomUUID().toString();
        BookingService bookings = new BookingService(Duration.ofMinutes(2), testKey);

        bookings.reserve(hall, 1);

        assertThrows(SecurityException.class, () -> bookings.cancel(hall, 1, null));
        assertThrows(SecurityException.class, () -> bookings.cancel(hall, 1, UUID.randomUUID().toString()));
        assertFalse(hall.isSeatAvailable(1));
        assertTrue(bookings.cancel(hall, 1, testKey));
        assertTrue(hall.isSeatAvailable(1));
        assertFalse(bookings.cancel(hall, 1, testKey));
    }

    @Test
    void cancelledHoldCannotReleasePurchasedSeat() {
        Session hall = new Session(1, new Movie(1, "Interstellar"), 3);
        TicketService tickets = new TicketService(new InMemoryTicketRepository());
        String testKey = UUID.randomUUID().toString();
        BookingService bookings = new BookingService(Duration.ofMinutes(2), testKey);

        bookings.reserve(hall, 1);
        assertThrows(IllegalStateException.class, () -> tickets.buyTicket(hall, 1));
        assertTrue(bookings.cancel(hall, 1, testKey));
        tickets.buyTicket(hall, 1);
        assertFalse(bookings.cancel(hall, 1, testKey));
        assertFalse(hall.isSeatAvailable(1));
    }

    private static class AdjustableClock extends Clock {
        private Instant now;

        AdjustableClock(Instant now) {
            this.now = now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(now, zone);
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
