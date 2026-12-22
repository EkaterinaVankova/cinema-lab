package by.ipprpo.cinema;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class Session {
    private final int id;
    private final Movie movie;
    private final int totalSeats;
    private final Clock clock;
    private final Map<Integer, Instant> heldSeats = new HashMap<>();
    private final Set<Integer> occupiedSeats = new HashSet<>();

    public Session(int id, Movie movie, int totalSeats) {
        this(id, movie, totalSeats, Clock.systemUTC());
    }

    Session(int id, Movie movie, int totalSeats, Clock clock) {
        if (totalSeats <= 0) {
            throw new IllegalArgumentException("Количество мест должно быть больше 0");
        }

        this.id = id;
        this.movie = movie;
        this.totalSeats = totalSeats;
        this.clock = clock;
    }

    public int getId() {
        return id;
    }

    public Movie getMovie() {
        return movie;
    }

    public int getTotalSeats() {
        return totalSeats;
    }

    public synchronized boolean isSeatAvailable(int seatNumber) {
        return seatNumber >= 1 && seatNumber <= totalSeats
                && !occupiedSeats.contains(seatNumber) && activeHold(seatNumber, clock.instant()) == null;
    }

    public synchronized void occupySeat(int seatNumber) {
        if (!isSeatAvailable(seatNumber)) {
            throw new IllegalArgumentException("Место недоступно: " + seatNumber);
        }
        occupiedSeats.add(seatNumber);
    }

    synchronized Instant holdSeat(int seatNumber, Duration duration) {
        if (seatNumber < 1 || seatNumber > totalSeats) {
            throw new IllegalArgumentException("Seat must be between 1 and " + totalSeats + ".");
        }
        Instant now = clock.instant();
        if (occupiedSeats.contains(seatNumber) || activeHold(seatNumber, now) != null) {
            throw new IllegalStateException("Seat is already held or sold.");
        }
        Instant expiresAt = now.plus(duration);
        heldSeats.put(seatNumber, expiresAt);
        return expiresAt;
    }

    synchronized boolean cancelHold(int seatNumber) {
        if (activeHold(seatNumber, clock.instant()) == null) {
            return false;
        }
        heldSeats.remove(seatNumber);
        return true;
    }

    private Instant activeHold(int seatNumber, Instant now) {
        Instant expiry = heldSeats.get(seatNumber);
        if (expiry != null && !expiry.isAfter(now)) {
            heldSeats.remove(seatNumber);
            return null;
        }
        return expiry;
    }
}
