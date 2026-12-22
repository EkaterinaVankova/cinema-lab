package by.ipprpo.cinema;

import com.sun.net.httpserver.HttpServer;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Application {

    private static final Logger log = LoggerFactory.getLogger(Application.class);
    private static final int METRICS_PORT = 8081;

    public static void main(String[] args) throws IOException {
        int result = run(args);
        if (result != 0) {
            System.exit(result);
        }
    }

    private static int run(String[] args) throws IOException {
        String mode = args.length == 0 ? "" : args[0];
        if (args.length > 1 || (!mode.isEmpty() && !mode.equals("--check-config")
                && !mode.equals("--demo") && !mode.equals("--demo-admin"))) {
            log.error("Usage: java -jar cinema-system-1.0-SNAPSHOT.jar [--check-config | --demo | --demo-admin]");
            return 2;
        }

        ApplicationConfig config;
        try {
            config = ApplicationConfig.load(System.getProperty("app.config"), System.getenv("APP_CONFIG"));
        } catch (IllegalArgumentException ex) {
            log.error("Configuration error: {}", ex.getMessage());
            return 2;
        }
        log.info("Configuration loaded: environment={}, hall capacity={}, hold={} min",
                config.environment(), config.hallCapacity(), config.holdDuration().toMinutes());

        if (mode.equals("--check-config")) {
            return 0;
        }

        boolean cancelDemo = mode.equals("--demo-admin");
        String cancellationKey = System.getenv("CINEMA_CANCEL_KEY");
        if (cancelDemo && (cancellationKey == null || cancellationKey.isBlank())) {
            log.error("Cancellation demo requires CINEMA_CANCEL_KEY.");
            return 2;
        }

        Movie movie = new Movie(1, "Interstellar");
        Session session = new Session(1, movie, config.hallCapacity());
        BookingService bookings = new BookingService(config.holdDuration(), cancellationKey);
        showReservation(bookings, session, 1);
        showReservation(bookings, session, 1);
        showReservation(bookings, session, 4);
        showReservation(bookings, session, 7);

        if (cancelDemo) {
            try {
                bookings.cancel(session, 1, null);
                log.error("Cancellation unexpectedly succeeded without a key.");
                return 1;
            } catch (SecurityException ex) {
                log.info("Cancellation without a key rejected.");
            }
            if (!bookings.cancel(session, 1, cancellationKey)) {
                log.error("Cancellation failed: seat 1 has no active reservation.");
                return 1;
            }
            log.info("Booking cancelled for seat 1. Seat available: {}", session.isSeatAvailable(1));
        }

        if (mode.isEmpty()) {
            PrometheusMeterRegistry registry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
            Session metricsSession = new Session(2, movie, config.hallCapacity());
            TicketService tickets = new TicketService(new InMemoryTicketRepository(), registry);
            tickets.buyTicket(metricsSession, 1);
            try {
                tickets.buyTicket(metricsSession, 1);
            } catch (IllegalStateException ex) {
                log.info("Duplicate purchase rejected for seat 1.");
            }
            startMetricsServer(registry, METRICS_PORT);
            log.info("Metrics endpoint: http://localhost:{}/metrics. Press Ctrl+C to stop.", METRICS_PORT);
        }
        return 0;
    }

    private static void showReservation(BookingService bookings, Session session, int seatNumber) {
        try {
            Instant expiresAt = bookings.reserve(session, seatNumber);
            log.info("Reserved seat {} until {}", seatNumber, expiresAt);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            log.info("Reservation rejected for seat {}: {}", seatNumber, ex.getMessage());
        }
    }

    private static void startMetricsServer(PrometheusMeterRegistry registry, int port)
            throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/metrics", exchange -> {
            String scrapeData = registry.scrape();
            byte[] payload = scrapeData.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders()
                    .set("Content-Type", "text/plain; version=0.0.4; charset=utf-8");
            exchange.sendResponseHeaders(200, payload.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(payload);
            }
        });
        server.start();
    }
}
