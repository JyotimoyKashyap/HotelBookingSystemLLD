package com.jyotimoykashyap.hotelbookingsystemlld.services;

import com.jyotimoykashyap.hotelbookingsystemlld.dto.PaymentRequest;
import com.jyotimoykashyap.hotelbookingsystemlld.dto.PaymentResponse;
import com.jyotimoykashyap.hotelbookingsystemlld.entities.Booking;
import com.jyotimoykashyap.hotelbookingsystemlld.entities.BookingStatus;
import com.jyotimoykashyap.hotelbookingsystemlld.entities.Payment;
import com.jyotimoykashyap.hotelbookingsystemlld.entities.PaymentStatus;
import com.jyotimoykashyap.hotelbookingsystemlld.exceptions.ConflictException;
import com.jyotimoykashyap.hotelbookingsystemlld.exceptions.ResourceNotFoundException;
import com.jyotimoykashyap.hotelbookingsystemlld.repositories.BookingRepository;
import com.jyotimoykashyap.hotelbookingsystemlld.repositories.PaymentRepository;
import com.jyotimoykashyap.hotelbookingsystemlld.services.payment.PaymentProcessor;
import com.jyotimoykashyap.hotelbookingsystemlld.services.payment.PaymentProcessor.PaymentResult;
import com.jyotimoykashyap.hotelbookingsystemlld.services.payment.PaymentProcessorFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.util.Locale;
import java.util.Optional;

@Service
public class PaymentService {

    private static final int MAX_INVENTORY_RELEASE_RETRIES = 3;

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final PaymentProcessorFactory processorFactory;
    private final RoomInventoryService roomInventoryService;
    private final TransactionTemplate transactionTemplate;
    private final JsonMapper jsonMapper;

    public PaymentService(
            PaymentRepository paymentRepository,
            BookingRepository bookingRepository,
            PaymentProcessorFactory processorFactory,
            RoomInventoryService roomInventoryService,
            TransactionTemplate transactionTemplate,
            JsonMapper jsonMapper
    ) {
        this.paymentRepository = paymentRepository;
        this.bookingRepository = bookingRepository;
        this.processorFactory = processorFactory;
        this.roomInventoryService = roomInventoryService;
        this.transactionTemplate = transactionTemplate;
        this.jsonMapper = jsonMapper;
    }

    /**
     * Processes an idempotent payment for a {@code PENDING_PAYMENT} booking and updates booking status
     * (and releases held inventory on payment failure).
     */
    public PaymentResponse processPayment(String bookingId, PaymentRequest request) {
        String idempotencyKey = request.idempotencyKey().trim();
        String normalizedMethod = request.method().trim().toUpperCase(Locale.ROOT);

        Optional<Payment> existingPayment = paymentRepository.findByIdempotencyKey(idempotencyKey);
        if (existingPayment.isPresent()) {
            return replayExistingPayment(existingPayment.get(), bookingId, normalizedMethod);
        }

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
            throw new ConflictException(
                    "Booking '" + bookingId + "' is not payable in status " + booking.getStatus()
            );
        }

        PaymentProcessor processor = processorFactory.getProcessor(normalizedMethod);
        // Execute validation and gateway charge once before persistence/inventory-release retries.
        PaymentResult result = processor.process(booking.getTotalAmount(), request.details());
        String detailsJson = serializeDetails(request);

        return persistPaymentOutcome(bookingId, idempotencyKey, normalizedMethod, detailsJson, result);
    }

    private PaymentResponse persistPaymentOutcome(
            String bookingId,
            String idempotencyKey,
            String normalizedMethod,
            String detailsJson,
            PaymentResult result
    ) {
        for (int attempt = 1; attempt <= MAX_INVENTORY_RELEASE_RETRIES; attempt++) {
            try {
                return transactionTemplate.execute(status -> {
                    Booking booking = bookingRepository.findById(bookingId)
                            .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));
                    if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
                        throw new ConflictException(
                                "Booking '" + bookingId + "' is not payable in status " + booking.getStatus()
                        );
                    }

                    BookingStatus nextStatus = result.status() == PaymentStatus.SUCCESS
                            ? BookingStatus.CONFIRMED
                            : BookingStatus.PAYMENT_FAILED;

                    booking.setStatus(nextStatus);
                    bookingRepository.save(booking);

                    Payment payment = paymentRepository.save(new Payment(
                            booking,
                            idempotencyKey,
                            normalizedMethod,
                            booking.getTotalAmount(),
                            result.status(),
                            result.gatewayReference(),
                            detailsJson
                    ));

                    if (nextStatus == BookingStatus.PAYMENT_FAILED) {
                        roomInventoryService.releaseRooms(
                                booking.getRoomType().getId(),
                                booking.getCheckIn(),
                                booking.getCheckOut(),
                                booking.getRoomsBooked()
                        );
                    }

                    return toPaymentResponse(payment, nextStatus);
                });
            } catch (DataIntegrityViolationException ex) {
                Optional<Payment> winner = paymentRepository.findByIdempotencyKey(idempotencyKey);
                if (winner.isPresent()) {
                    return replayExistingPayment(winner.get(), bookingId, normalizedMethod);
                }
                throw new ConflictException("Concurrent payment conflict for booking '" + bookingId + "'");
            } catch (OptimisticLockingFailureException ex) {
                if (attempt == MAX_INVENTORY_RELEASE_RETRIES) {
                    throw new ConflictException("Concurrent inventory update conflict during payment release");
                }
            }
        }
        throw new ConflictException("Concurrent inventory update conflict during payment release");
    }

    private PaymentResponse replayExistingPayment(
            Payment existing,
            String bookingId,
            String normalizedMethod
    ) {
        if (!existing.getBooking().getId().equals(bookingId)
                || !existing.getMethod().equalsIgnoreCase(normalizedMethod)) {
            throw new ConflictException(
                    "Idempotency key '" + existing.getIdempotencyKey() + "' was already used for a different payment"
            );
        }
        return toPaymentResponse(existing, existing.getBooking().getStatus());
    }

    private PaymentResponse toPaymentResponse(Payment payment, BookingStatus bookingStatus) {
        return new PaymentResponse(
                payment.getId(),
                payment.getBooking().getId(),
                payment.getMethod(),
                payment.getAmount(),
                payment.getStatus().name(),
                bookingStatus.name(),
                payment.getGatewayReference(),
                payment.getProcessedAt()
        );
    }

    private String serializeDetails(PaymentRequest request) {
        return jsonMapper.writeValueAsString(request.details());
    }
}
