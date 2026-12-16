package com.campus.events.service;

import com.campus.events.model.Event;
import com.campus.events.model.Ticket;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Builds a one-page PDF ticket with the QR code drawn as vector squares (REQ-16). */
@Service
public class TicketPdfService {

    public byte[] build(Ticket t, Event e, String qrPayload) {
        try {
            DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC);
            StringBuilder c = new StringBuilder();
            c.append("BT /F1 22 Tf 50 780 Td (").append(esc("EVENT TICKET")).append(") Tj ET\n");
            String[] lines = {
                    e.getTitle(),
                    "Date: " + f.format(e.getStartTime()),
                    "Venue: " + e.getVenue() + ", " + e.getLocation(),
                    "Ticket type: " + t.getTicketTypeName(),
                    "Holder: " + t.getOwnerName(),
                    "Ticket ID: " + t.getId(),
                    "Order ID: " + t.getOrderId()};
            int y = 745;
            for (String l : lines) {
                c.append("BT /F1 12 Tf 50 ").append(y).append(" Td (").append(esc(l)).append(") Tj ET\n");
                y -= 20;
            }
            BitMatrix m = new QRCodeWriter().encode(qrPayload, BarcodeFormat.QR_CODE, 0, 0,
                    Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 1));
            int n = m.getWidth();
            double cell = 200.0 / n, ox = 50, oy = y - 230;
            c.append("0 g\n");
            for (int row = 0; row < n; row++) {
                for (int col = 0; col < n; col++) {
                    if (m.get(col, row)) {
                        c.append(fmt(ox + col * cell)).append(' ').append(fmt(oy + (n - 1 - row) * cell)).append(' ')
                                .append(fmt(cell)).append(' ').append(fmt(cell)).append(" re f\n");
                    }
                }
            }
            c.append("BT /F1 9 Tf 50 ").append((int) oy - 14).append(" Td (Present this code at the entrance. Do not share it.) Tj ET\n");
            return assemble(c.toString());
        } catch (Exception ex) {
            throw new IllegalStateException("Could not build PDF", ex);
        }
    }

    private static String fmt(double d) { return String.format(java.util.Locale.ROOT, "%.2f", d); }

    private static String esc(String s) {
        StringBuilder b = new StringBuilder();
        for (char ch : s.toCharArray()) {
            if (ch == '(' || ch == ')' || ch == '\\') b.append('\\');
            b.append(ch < 256 ? ch : '?');
        }
        return b.toString();
    }

    private byte[] assemble(String content) {
        List<String> objs = new ArrayList<>();
        objs.add("<< /Type /Catalog /Pages 2 0 R >>");
        objs.add("<< /Type /Pages /Kids [3 0 R] /Count 1 >>");
        objs.add("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 5 0 R /Resources << /Font << /F1 4 0 R >> >> >>");
        objs.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>");
        objs.add("<< /Length " + content.getBytes(StandardCharsets.ISO_8859_1).length + " >>\nstream\n" + content + "endstream");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        List<Integer> offsets = new ArrayList<>();
        write(out, "%PDF-1.4\n");
        for (int i = 0; i < objs.size(); i++) {
            offsets.add(out.size());
            write(out, (i + 1) + " 0 obj\n" + objs.get(i) + "\nendobj\n");
        }
        int xref = out.size();
        StringBuilder x = new StringBuilder("xref\n0 " + (objs.size() + 1) + "\n0000000000 65535 f \n");
        for (int off : offsets) x.append(String.format("%010d 00000 n \n", off));
        x.append("trailer\n<< /Size ").append(objs.size() + 1).append(" /Root 1 0 R >>\nstartxref\n").append(xref).append("\n%%EOF");
        write(out, x.toString());
        return out.toByteArray();
    }

    private static void write(ByteArrayOutputStream o, String s) {
        byte[] b = s.getBytes(StandardCharsets.ISO_8859_1);
        o.write(b, 0, b.length);
    }
}
