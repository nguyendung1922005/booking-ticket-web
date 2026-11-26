package com.ticketbooking.util;

import com.ticketbooking.model.Booking;
import com.ticketbooking.model.Ticket;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * TicketPdfGenerator - Tiện ích tạo nội dung vé (text format)
 * Có thể mở rộng để tích hợp iText/Apache PDFBox sau.
 */
@Component
public class TicketPdfGenerator {

    /**
     * Sinh nội dung văn bản cho vé (dùng để in hoặc hiển thị)
     */
    public String generateTicketText(Booking booking, List<Ticket> tickets) {
        StringBuilder sb = new StringBuilder();
        sb.append("============================================\n");
        sb.append("         VÉ ĐI LẠI - TICKET BOOKING        \n");
        sb.append("============================================\n");
        sb.append("Mã đặt vé: ").append(booking.getBookingCode()).append("\n");
        sb.append("Tuyến:     ")
          .append(booking.getTrip().getRoute().getOrigin())
          .append(" → ")
          .append(booking.getTrip().getRoute().getDestination())
          .append("\n");
        sb.append("Khởi hành: ").append(booking.getTrip().getDepartureTime()).append("\n");
        sb.append("Phương tiện: ").append(booking.getTrip().getVehicle().getName()).append("\n");
        sb.append("--------------------------------------------\n");

        for (int i = 0; i < tickets.size(); i++) {
            Ticket t = tickets.get(i);
            sb.append("VÉ ").append(i + 1).append(":\n");
            sb.append("  Hành khách: ").append(t.getPassengerName()).append("\n");
            sb.append("  CCCD/CMT:   ").append(t.getPassengerIdCard() != null ? t.getPassengerIdCard() : "N/A").append("\n");
            sb.append("  Số ghế:     ").append(t.getTripSeat().getSeat().getSeatNumber())
              .append(" (").append(t.getTripSeat().getSeat().getSeatType()).append(")\n");
            sb.append("  Giá:        ").append(t.getPrice()).append(" VNĐ\n");
            sb.append("  Trạng thái: ").append(t.getStatus()).append("\n");
        }

        sb.append("============================================\n");
        sb.append("Tổng tiền: ").append(booking.getTotalAmount()).append(" VNĐ\n");
        sb.append("Trạng thái đơn: ").append(booking.getStatus()).append("\n");
        sb.append("============================================\n");
        return sb.toString();
    }
}
