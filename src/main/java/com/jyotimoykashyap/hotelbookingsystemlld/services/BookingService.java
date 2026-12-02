package com.jyotimoykashyap.hotelbookingsystemlld.services;

import com.jyotimoykashyap.hotelbookingsystemlld.dto.BookingResponse;
import com.jyotimoykashyap.hotelbookingsystemlld.dto.CancelBookingRequest;
import com.jyotimoykashyap.hotelbookingsystemlld.dto.CancelBookingResponse;
import com.jyotimoykashyap.hotelbookingsystemlld.dto.CreateBookingRequest;
import org.springframework.stereotype.Service;

@Service
public class BookingService {

    public BookingResponse createBooking(CreateBookingRequest request) {
        throw new UnsupportedOperationException("BookingService.createBooking is not implemented yet");
    }

    public BookingResponse getBooking(String bookingId) {
        throw new UnsupportedOperationException("BookingService.getBooking is not implemented yet");
    }

    public CancelBookingResponse cancelBooking(String bookingId, CancelBookingRequest request) {
        throw new UnsupportedOperationException("BookingService.cancelBooking is not implemented yet");
    }
}
