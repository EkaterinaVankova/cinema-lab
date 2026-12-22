package by.ipprpo.cinema;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;

public class BookingService {

    private final Duration holdDuration;
    private final String cancellationKey;

    public BookingService(Duration holdDuration, String cancellationKey) {
        this.holdDuration = holdDuration;
        this.cancellationKey = cancellationKey;
    }

    public Instant reserve(Session session, int seatNumber) {
        return session.holdSeat(seatNumber, holdDuration);
    }

    public boolean cancel(Session session, int seatNumber, String suppliedKey) {
        if (cancellationKey == null || cancellationKey.isBlank() || suppliedKey == null
                || !MessageDigest.isEqual(cancellationKey.getBytes(StandardCharsets.UTF_8),
                        suppliedKey.getBytes(StandardCharsets.UTF_8))) {
            throw new SecurityException("Cancellation denied: a valid test key is required.");
        }
        return session.cancelHold(seatNumber);
    }
}
