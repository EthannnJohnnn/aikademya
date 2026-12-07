package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.ModuleCertificateResponse;
import java.awt.Color;
import java.io.*;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CertificatePdfService {
    private PDType0Font font(PDDocument document) throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/fonts/NotoSans-Regular.ttf")) {
            if (stream == null) throw new IOException("Certificate font unavailable");
            return PDType0Font.load(document, stream);
        }
    }
    // Reject unsupported text before issuing an immutable award, never replace name glyphs silently.
    public void validateText(String text) {
        try (PDDocument document = new PDDocument()) {
            if (text == null || text.isBlank() || text.codePoints().anyMatch(Character::isISOControl))
                throw new IllegalArgumentException("Invalid certificate text");
            font(document).getStringWidth(text);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Certificate text contains unsupported characters");
        } catch (IOException e) {
            throw new IllegalStateException("Certificate font unavailable", e);
        }
    }

    public byte[] generate(ModuleCertificateResponse c) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(new PDRectangle(842, 595));
            document.addPage(page);
            document.getDocumentInformation().setTitle("AIKademya - " + c.trainingTitle());
            PDType0Font font = font(document);
            try (PDPageContentStream out = new PDPageContentStream(document, page)) {
                out.setStrokingColor(new Color(49, 87, 153));
                out.setLineWidth(2); out.addRect(28, 28, 786, 539); out.stroke();
                out.setNonStrokingColor(new Color(23, 32, 51));
                line(out, font, "AIKademya", 18, 518);
                line(out, font, "CERTIFICATE OF MODULE COMPLETION", 25, 470);
                line(out, font, "Awarded to", 13, 427);
                block(out, font, c.recipientName(), 27, 389, 650, 3);
                line(out, font, "for recorded completion of", 13, 296);
                block(out, font, c.trainingTitle(), 21, 264, 650, 4);
                line(out, font, "Issued: " + DateTimeFormatter.ISO_LOCAL_DATE.withZone(ZoneOffset.UTC).format(c.issuedAt()) + " (UTC)", 12, 141);
                line(out, font, "Certificate ID: " + c.verificationCode(), 11, 117);
                line(out, font, "Based on self-reported module progress recorded in AIKademya.", 10, 76);
                line(out, font, "This certificate does not verify assessment scores or independently assessed proficiency.", 9, 58);
            }
            document.save(bytes);
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Certificate PDF could not be generated", e);
        }
    }
    private void line(PDPageContentStream out, PDType0Font font, String text, float size, float y) throws IOException {
        float width = font.getStringWidth(text) / 1000 * size;
        out.beginText(); out.setFont(font, size); out.newLineAtOffset((842 - width) / 2, y);
        out.showText(text); out.endText();
    }
    private void block(PDPageContentStream out, PDType0Font font, String text, float size, float y,
            float width, int maxLines) throws IOException {
        List<String> lines;
        do { lines = wrap(font, text, size, width); if (lines.size() <= maxLines) break; size -= 1; } while (size > 10);
        for (String value : lines) { line(out, font, value, size, y); y -= size + 5; }
    }
    private List<String> wrap(PDType0Font font, String text, float size, float width) throws IOException {
        List<String> lines = new ArrayList<>();
        String current = "";
        // Character wrapping also handles a single long unbroken title/name.
        for (int cp : text.codePoints().toArray()) {
            String next = new String(Character.toChars(cp));
            if (font.getStringWidth(current + next) / 1000 * size > width && !current.isEmpty()) {
                int space = current.lastIndexOf(' ');
                if (space > 0) { lines.add(current.substring(0, space)); current = current.substring(space + 1); }
                else { lines.add(current); current = ""; }
            }
            current += next;
        }
        if (!current.isEmpty()) lines.add(current.strip());
        return lines;
    }
}
