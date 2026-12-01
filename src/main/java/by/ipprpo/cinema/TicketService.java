package by.ipprpo.cinema;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TicketService {

    private static final Logger log = LoggerFactory.getLogger(TicketService.class);
    private final TicketRepository ticketRepository;
    private int nextTicketId = 1;

    public TicketService(TicketRepository ticketRepository) {
        this.ticketRepository = ticketRepository;
    }
//11111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111111
    public Ticket buyTicket(Session session, int seatNumber) {
        log.info("Booking ticket request: sessionId={}, seatNumber={}", session.getId(), seatNumber);

        try {
            if (!session.isSeatAvailable(seatNumber)) {
                log.warn("Seat is unavailable: sessionId={}, seatNumber={}", session.getId(), seatNumber);
                throw new IllegalStateException("Место недоступно: " + seatNumber);
            }

            if (ticketRepository.existsBySessionAndSeat(session, seatNumber)) {
                log.warn("Seat is already occupied: sessionId={}, seatNumber={}", session.getId(), seatNumber);
                throw new IllegalStateException("Это место уже продано");
            }

            Ticket ticket = new Ticket(nextTicketId++, session, seatNumber);
            session.occupySeat(seatNumber);
            ticketRepository.save(ticket);

            log.info("Ticket purchased successfully: ticketId={}, sessionId={}, seatNumber={}",
                    ticket.getId(), session.getId(), seatNumber);
            return ticket;
        } catch (RuntimeException ex) {
            log.error("Ticket purchase failed: sessionId={}, seatNumber={}, reason={}",
                    session.getId(), seatNumber, ex.getMessage());
            throw ex;
        }
    }
}