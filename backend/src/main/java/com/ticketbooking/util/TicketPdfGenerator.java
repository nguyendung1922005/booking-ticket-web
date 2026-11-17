package com.ticketbooking.util;

import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.Border;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.ticketbooking.model.Ticket;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

@Slf4j
@Component
public class TicketPdfGenerator {

    public ByteArrayInputStream generateTicketPdf(Ticket ticket) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        try {
            PdfWriter writer = new PdfWriter(out);
            PdfDocument pdf = new PdfDocument(writer);
            Document document = new Document(pdf);

            // Title Header
            Paragraph title = new Paragraph("ELECTRONIC BOARDING PASS / TICKET")
                    .setFontSize(20)
                    .setBold()
                    .setFontColor(ColorConstants.BLUE)
                    .setTextAlignment(TextAlignment.CENTER);
            document.add(title);

            Paragraph subtitle = new Paragraph("Ticket Booking System")
                    .setFontSize(12)
                    .setFontColor(ColorConstants.GRAY)
                    .setTextAlignment(TextAlignment.CENTER)
                    .setMarginBottom(20);
            document.add(subtitle);

            // Ticket Information Table
            Table table = new Table(UnitValue.createPercentArray(new float[]{30f, 70f}));
            table.setWidth(UnitValue.createPercentValue(100));

            addTableRow(table, "Ticket Number:", ticket.getTicketNumber() != null ? ticket.getTicketNumber() : "N/A");
            addTableRow(table, "Booking Reference:", ticket.getBooking() != null ? ticket.getBooking().getBookingReference() : "N/A");
            addTableRow(table, "Passenger Name:", ticket.getPassengerName() != null ? ticket.getPassengerName() : "N/A");
            addTableRow(table, "ID / Passport:", ticket.getPassengerIdCard() != null ? ticket.getPassengerIdCard() : "N/A");

            if (ticket.getBooking() != null && ticket.getBooking().getTrip() != null) {
                var trip = ticket.getBooking().getTrip();
                addTableRow(table, "Trip Number:", trip.getTripNumber());
                addTableRow(table, "Type:", trip.getTripType() != null ? trip.getTripType().name() : "N/A");

                if (trip.getRoute() != null) {
                    addTableRow(table, "Origin:", trip.getRoute().getOrigin());
                    addTableRow(table, "Destination:", trip.getRoute().getDestination());
                }

                addTableRow(table, "Departure Time:", DateTimeUtil.formatDateTime(trip.getDepartureTime()));
                addTableRow(table, "Arrival Time:", DateTimeUtil.formatDateTime(trip.getArrivalTime()));
            }

            if (ticket.getSeat() != null) {
                addTableRow(table, "Seat Number:", ticket.getSeat().getSeatNumber());
                addTableRow(table, "Seat Class:", ticket.getSeat().getSeatClass());
            }

            addTableRow(table, "Fare Price:", ticket.getPrice() != null ? ticket.getPrice().toString() + " VND" : "N/A");
            addTableRow(table, "Issue Date:", DateTimeUtil.formatDateTime(ticket.getIssuedAt()));

            document.add(table);

            // Footer Notice
            Paragraph footer = new Paragraph("\nPlease present this boarding pass along with valid identification at the counter.\nThank you for choosing our service!")
                    .setFontSize(10)
                    .setFontColor(ColorConstants.DARK_GRAY)
                    .setTextAlignment(TextAlignment.CENTER)
                    .setMarginTop(30);
            document.add(footer);

            document.close();
        } catch (Exception e) {
            log.error("Error generating ticket PDF", e);
            throw new RuntimeException("Could not generate ticket PDF: " + e.getMessage(), e);
        }

        return new ByteArrayInputStream(out.toByteArray());
    }

    private void addTableRow(Table table, String header, String value) {
        Cell headerCell = new Cell().add(new Paragraph(header).setBold())
                .setBorder(Border.NO_BORDER)
                .setPadding(4f);
        Cell valueCell = new Cell().add(new Paragraph(value))
                .setBorder(Border.NO_BORDER)
                .setPadding(4f);

        table.addCell(headerCell);
        table.addCell(valueCell);
    }
}
