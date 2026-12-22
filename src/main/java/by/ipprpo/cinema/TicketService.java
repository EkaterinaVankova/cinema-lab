package by.ipprpo.cinema;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TicketService {

    private static final Logger log = LoggerFactory.getLogger(TicketService.class);

    private final TicketRepository ticketRepository;
    private final Counter totalOperationsCounter;
    private final Counter successOperationsCounter;
    private final Counter errorOperationsCounter;
    private final Counter ticketsSoldCounter;
    private final Counter successfulPurchasesCounter;
    private final Counter occupiedSeatErrorsCounter;
    private final Timer purchaseDurationTimer;
    private int nextTicketId = 1;

    public TicketService(TicketRepository ticketRepository) {
        this(ticketRepository, new SimpleMeterRegistry());
    }

    public TicketService(TicketRepository ticketRepository, MeterRegistry registry) {
        this.ticketRepository = ticketRepository;
        this.totalOperationsCounter = Counter.builder("application_operations_total")
                .description("Total number of operations")
                .register(registry);
        this.successOperationsCounter = Counter.builder("application_operations_success_total")
                .description("Total number of successful operations")
                .register(registry);
        this.errorOperationsCounter = Counter.builder("application_operations_error_total")
                .description("Total number of failed operations")
                .register(registry);
        this.ticketsSoldCounter = Counter.builder("cinema_tickets_sold_total")
                .description("Total number of cinema tickets sold")
                .register(registry);
        this.successfulPurchasesCounter = Counter.builder("cinema_ticket_purchases_success_total")
                .description("Number of successful ticket purchases")
                .register(registry);
        this.occupiedSeatErrorsCounter = Counter.builder("cinema_seat_already_taken_errors_total")
                .description("Attempts to select an already occupied seat")
                .register(registry);
        this.purchaseDurationTimer = Timer.builder("cinema_ticket_purchase_duration")
                .description("Duration of ticket purchase operations")
                .register(registry);
    }

    public Ticket buyTicket(Session session, int seatNumber) {
        return purchaseDurationTimer.record(() -> {
            totalOperationsCounter.increment();
            log.info("Booking ticket request: sessionId={}, seatNumber={}",
                    session.getId(), seatNumber);

            try {
                if (!session.isSeatAvailable(seatNumber)) {
                    errorOperationsCounter.increment();
                    log.warn("Seat is unavailable: sessionId={}, seatNumber={}",
                            session.getId(), seatNumber);
                    throw new IllegalStateException("Seat is unavailable: " + seatNumber);
                }

                if (ticketRepository.existsBySessionAndSeat(session, seatNumber)) {
                    errorOperationsCounter.increment();
                    occupiedSeatErrorsCounter.increment();
                    log.warn("Seat is already occupied: sessionId={}, seatNumber={}",
                            session.getId(), seatNumber);
                    throw new IllegalStateException("Seat is already occupied");
                }

                Ticket ticket = new Ticket(nextTicketId++, session, seatNumber);
                session.occupySeat(seatNumber);
                ticketRepository.save(ticket);

                successOperationsCounter.increment();
                successfulPurchasesCounter.increment();
                ticketsSoldCounter.increment();
                log.info("Ticket purchased successfully: ticketId={}, sessionId={}, seatNumber={}",
                        ticket.getId(), session.getId(), seatNumber);
                return ticket;
            } catch (RuntimeException ex) {
                if (!(ex instanceof IllegalStateException)) {
                    errorOperationsCounter.increment();
                }
                log.error("Ticket purchase failed: sessionId={}, seatNumber={}, reason={}",
                        session.getId(), seatNumber, ex.getMessage());
                throw ex;
            }
        });
    }
}