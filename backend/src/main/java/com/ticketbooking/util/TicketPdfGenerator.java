package com.ticketbooking.util;

import com.itextpdf.io.font.PdfEncodings;
import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.Border;
import com.itextpdf.layout.borders.DashedBorder;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.AreaBreak;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.AreaBreakType;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.ticketbooking.model.Booking;
import com.ticketbooking.model.Ticket;
import com.ticketbooking.model.Trip;
import com.ticketbooking.model.enums.VehicleType;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

/**
 * TicketPdfGenerator - Sinh vé điện tử / Boarding Pass dạng PDF (iText 7) và văn bản.
 */
@Component
public class TicketPdfGenerator {

    private static final DeviceRgb ACCENT_COLOR = new DeviceRgb(15, 118, 110);
    private static final DeviceRgb SURFACE_TINT = new DeviceRgb(245, 247, 250);
    private static final DeviceRgb MUTED_TEXT = new DeviceRgb(107, 116, 135);
    private static final DeviceRgb DARK_TEXT = new DeviceRgb(17, 24, 39);
    private static final DeviceRgb BORDER_COLOR = new DeviceRgb(207, 212, 220);

    private static final List<String> UNICODE_REGULAR_FONTS = List.of(
            "C:\\Windows\\Fonts\\arial.ttf",
            "C:\\Windows\\Fonts\\tahoma.ttf",
            "C:\\Windows\\Fonts\\segoeui.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
            "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf"
    );

    private static final List<String> UNICODE_BOLD_FONTS = List.of(
            "C:\\Windows\\Fonts\\arialbd.ttf",
            "C:\\Windows\\Fonts\\tahomabd.ttf",
            "C:\\Windows\\Fonts\\segoeuib.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
            "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf"
    );

    /**
     * Xuất Boarding Pass PDF cho một vé.
     */
    public byte[] generateTicketPdf(Ticket ticket) {
        return generateBookingPdf(ticket.getBooking(), List.of(ticket));
    }

    /**
     * Xuất Boarding Pass PDF cho toàn bộ danh sách vé của một đơn đặt chỗ.
     */
    public byte[] generateBookingPdf(Booking booking, List<Ticket> tickets) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfWriter writer = new PdfWriter(out);
            PdfDocument pdfDoc = new PdfDocument(writer);
            Document document = new Document(pdfDoc, PageSize.A4);
            document.setMargins(28, 28, 28, 28);

            FontBundle fonts = loadFonts();

            for (int i = 0; i < tickets.size(); i++) {
                if (i > 0) {
                    document.add(new AreaBreak(AreaBreakType.NEXT_PAGE));
                }
                renderBoardingPass(document, booking, tickets.get(i), fonts);
            }

            document.close();
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Không thể tạo file PDF vé điện tử", ex);
        }
    }

    private void renderBoardingPass(Document doc, Booking booking, Ticket ticket, FontBundle fonts) {
        Trip trip = booking.getTrip();
        boolean isFlight = trip.getVehicle().getType() == VehicleType.FLIGHT;

        Table card = new Table(UnitValue.createPercentArray(new float[]{100}))
                .useAllAvailableWidth()
                .setBorder(new SolidBorder(BORDER_COLOR, 1));

        // Header bar
        Table headerTable = new Table(UnitValue.createPercentArray(new float[]{65, 35}))
                .useAllAvailableWidth();
        headerTable.addCell(new Cell()
                .setBorder(Border.NO_BORDER)
                .setBackgroundColor(ACCENT_COLOR)
                .setPadding(12)
                .add(new Paragraph(txt("TRAVELOKE · " + (isFlight ? "BOARDING PASS / THẺ LÊN MÁY BAY" : "E-TICKET / VÉ XE KHÁCH"), fonts))
                        .setFont(fonts.bold())
                        .setFontSize(12)
                        .setFontColor(ColorConstants.WHITE)));
        headerTable.addCell(new Cell()
                .setBorder(Border.NO_BORDER)
                .setBackgroundColor(ACCENT_COLOR)
                .setPadding(12)
                .setTextAlignment(TextAlignment.RIGHT)
                .add(new Paragraph(txt("MÃ VÉ: " + ticket.getTicketCode(), fonts))
                        .setFont(fonts.bold())
                        .setFontSize(11)
                        .setFontColor(ColorConstants.WHITE)));
        card.addCell(new Cell().setBorder(Border.NO_BORDER).setPadding(0).add(headerTable));

        // Route banner
        Table routeTable = new Table(UnitValue.createPercentArray(new float[]{42, 16, 42}))
                .useAllAvailableWidth()
                .setBackgroundColor(SURFACE_TINT);
        routeTable.addCell(buildRouteEndpointCell("ĐIỂM ĐI", trip.getRoute().getOrigin(),
                DateTimeUtil.formatDateTime(trip.getDepartureTime()), fonts, TextAlignment.LEFT));
        routeTable.addCell(new Cell()
                .setBorder(Border.NO_BORDER)
                .setPadding(14)
                .setTextAlignment(TextAlignment.CENTER)
                .add(new Paragraph(txt("→", fonts))
                        .setFont(fonts.bold())
                        .setFontSize(22)
                        .setFontColor(ACCENT_COLOR))
                .add(new Paragraph(txt(DateTimeUtil.formatMinutes(trip.getRoute().getDurationMinutes()), fonts))
                        .setFont(fonts.regular())
                        .setFontSize(9)
                        .setFontColor(MUTED_TEXT)));
        routeTable.addCell(buildRouteEndpointCell("ĐIỂM ĐẾN", trip.getRoute().getDestination(),
                DateTimeUtil.formatDateTime(trip.getArrivalTime()), fonts, TextAlignment.RIGHT));
        card.addCell(new Cell()
                .setBorder(Border.NO_BORDER)
                .setBorderBottom(new DashedBorder(BORDER_COLOR, 1))
                .setPadding(0)
                .add(routeTable));

        // Details grid
        Table details = new Table(UnitValue.createPercentArray(new float[]{34, 33, 33}))
                .useAllAvailableWidth()
                .setPadding(12);
        details.addCell(buildFieldCell("Hành khách", ticket.getPassengerName(), fonts));
        details.addCell(buildFieldCell("CCCD / Hộ chiếu",
                ticket.getPassengerIdCard() != null && !ticket.getPassengerIdCard().isBlank() ? ticket.getPassengerIdCard() : "N/A", fonts));
        details.addCell(buildFieldCell("Số điện thoại",
                ticket.getPassengerPhone() != null && !ticket.getPassengerPhone().isBlank() ? ticket.getPassengerPhone() : "N/A", fonts));

        details.addCell(buildFieldCell("Số ghế / Hạng ghế",
                ticket.getTripSeat().getSeat().getSeatNumber() + " (" + ticket.getTripSeat().getSeat().getSeatType() + ")", fonts));
        details.addCell(buildFieldCell("Phương tiện",
                trip.getVehicle().getName() + " (" + trip.getVehicle().getCode() + ")", fonts));
        details.addCell(buildFieldCell("Mã đặt chỗ (Booking)", booking.getBookingCode(), fonts));

        details.addCell(buildFieldCell("Giá vé", formatCurrency(ticket.getPrice()), fonts));
        details.addCell(buildFieldCell("Trạng thái vé", ticket.getStatus().name(), fonts));
        details.addCell(buildFieldCell("Trạng thái thanh toán", booking.getStatus().name(), fonts));

        card.addCell(new Cell().setBorder(Border.NO_BORDER).setPadding(8).add(details));

        // Footer stub
        card.addCell(new Cell()
                .setBorder(Border.NO_BORDER)
                .setBorderTop(new DashedBorder(BORDER_COLOR, 1))
                .setBackgroundColor(SURFACE_TINT)
                .setPadding(10)
                .add(new Paragraph(txt("Vui lòng có mặt trước giờ khởi hành 30 phút và xuất trình vé điện tử kèm giấy tờ tùy thân hợp lệ.", fonts))
                        .setFont(fonts.regular())
                        .setFontSize(9)
                        .setFontColor(MUTED_TEXT))
                .add(new Paragraph(txt("Booking: " + booking.getBookingCode() + "   |   Ticket: " + ticket.getTicketCode(), fonts))
                        .setFont(fonts.bold())
                        .setFontSize(9)
                        .setFontColor(DARK_TEXT)));

        doc.add(card);
    }

    private Cell buildRouteEndpointCell(String label, String city, String timeText, FontBundle fonts, TextAlignment align) {
        return new Cell()
                .setBorder(Border.NO_BORDER)
                .setPadding(14)
                .setTextAlignment(align)
                .add(new Paragraph(txt(label, fonts))
                        .setFont(fonts.regular())
                        .setFontSize(9)
                        .setFontColor(MUTED_TEXT))
                .add(new Paragraph(txt(city, fonts))
                        .setFont(fonts.bold())
                        .setFontSize(16)
                        .setFontColor(DARK_TEXT))
                .add(new Paragraph(txt(timeText, fonts))
                        .setFont(fonts.regular())
                        .setFontSize(10)
                        .setFontColor(ACCENT_COLOR));
    }

    private Cell buildFieldCell(String label, String value, FontBundle fonts) {
        return new Cell()
                .setBorder(Border.NO_BORDER)
                .setPadding(6)
                .add(new Paragraph(txt(label, fonts))
                        .setFont(fonts.regular())
                        .setFontSize(9)
                        .setFontColor(MUTED_TEXT))
                .add(new Paragraph(txt(value, fonts))
                        .setFont(fonts.bold())
                        .setFontSize(11)
                        .setFontColor(DARK_TEXT));
    }

    private String formatCurrency(BigDecimal amount) {
        if (amount == null) {
            return "0 VND";
        }
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        return nf.format(amount) + " VND";
    }

    private String txt(String input, FontBundle fonts) {
        if (input == null) {
            return "";
        }
        if (fonts.unicode()) {
            return input;
        }
        String replaced = input
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .replace("→", "->")
                .replace("·", "-");
        return Normalizer.normalize(replaced, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
    }

    private FontBundle loadFonts() throws IOException {
        PdfFont regular = findFirstSystemFont(UNICODE_REGULAR_FONTS);
        PdfFont bold = findFirstSystemFont(UNICODE_BOLD_FONTS);
        if (regular != null) {
            return new FontBundle(regular, bold != null ? bold : regular, true);
        }
        return new FontBundle(
                PdfFontFactory.createFont(StandardFonts.HELVETICA),
                PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD),
                false
        );
    }

    private PdfFont findFirstSystemFont(List<String> candidates) {
        for (String path : candidates) {
            File f = new File(path);
            if (f.exists() && f.isFile()) {
                try {
                    return PdfFontFactory.createFont(
                            f.getAbsolutePath(),
                            PdfEncodings.IDENTITY_H,
                            PdfFontFactory.EmbeddingStrategy.PREFER_EMBEDDED
                    );
                } catch (IOException ignored) {
                    // Try next candidate
                }
            }
        }
        return null;
    }

    private record FontBundle(PdfFont regular, PdfFont bold, boolean unicode) {
    }

    /**
     * Sinh nội dung văn bản cho vé (dùng để in hoặc hiển thị).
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
