package ru.itis.infrastructure.pdf;

import java.io.*;
import java.nio.file.*;
import java.text.Bidi;
import java.util.*;

import ru.itis.job.port.PdfRenderer;
import ru.itis.support.Messages;

import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.documentinterchange.markedcontent.PDPropertyList;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

/** Создаёт многостраничный PDF со встроенным Unicode-шрифтом и названием лекции. */
public final class PdfBoxRenderer implements PdfRenderer {
    private final Path font;
    public PdfBoxRenderer(String configured) {
        font = configured.isBlank() ? defaultFont() : Path.of(configured);
    }
    private static Path defaultFont() {
        return List.of("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", "C:/Windows/Fonts/arial.ttf",
                "/System/Library/Fonts/Supplemental/Arial.ttf").stream().map(Path::of)
                .filter(Files::isRegularFile).findFirst().orElseThrow(() -> new IllegalStateException(Messages.get("pdf.font.missing")));
    }

    @Override
    public byte[] render(String title, String summary) throws IOException {
        try (PDDocument document = new PDDocument(); InputStream input = Files.newInputStream(font);
             ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            PDType0Font typeface = PDType0Font.load(document, input, true);
            document.getDocumentInformation().setTitle(title);
            document.getDocumentInformation().setCreator(Messages.get("pdf.creator"));
            try (Layout layout = new Layout(document, typeface)) {
                layout.paragraph(title, 18);
                layout.space(12);
                for (String line : summary.split("\\R", -1)) {
                    boolean heading = line.stripLeading().startsWith("#");
                    String text = heading ? line.replaceFirst("^\\s*#+\\s*", "") : line;
                    layout.paragraph(text.replace("**", ""), heading ? 14 : 11);
                    layout.space(5);
                }
            }
            document.save(bytes);
            return bytes.toByteArray();
        }
    }

    private static final class Layout implements AutoCloseable {
        private static final float MARGIN = 48;
        private final PDDocument document;
        private final PDType0Font font;
        private PDPageContentStream stream;
        private float y;
        Layout(PDDocument document, PDType0Font font) { this.document = document; this.font = font; }
        void space(float amount) { y -= amount; }
        void paragraph(String source, float size) throws IOException {
            StringBuilder safe = new StringBuilder();
            for (int codepoint : source.codePoints().toArray()) {
                if (Character.isISOControl(codepoint)) { safe.append(' '); continue; }
                String symbol = new String(Character.toChars(codepoint));
                try { font.encode(symbol); safe.append(symbol); }
                catch (IllegalArgumentException exception) { safe.append('?'); }
            }
            String text = safe.toString();
            if (text.isBlank()) { space(size); return; }
            float width = PDRectangle.A4.getWidth() - 2 * MARGIN;
            int start = 0;
            while (start < text.length()) {
                int end = start;
                int lastSpace = -1;
                while (end < text.length()) {
                    int next = end + Character.charCount(text.codePointAt(end));
                    if (font.getStringWidth(text.substring(start, next)) * size / 1000 > width) { break; }
                    if (Character.isWhitespace(text.charAt(end))) { lastSpace = next; }
                    end = next;
                }
                if (end < text.length() && lastSpace > start) { end = lastSpace; }
                if (end == start) { end += Character.charCount(text.codePointAt(start)); }
                line(text.substring(start, end).stripTrailing(), size);
                start = end;
            }
        }
        private void line(String value, float size) throws IOException {
            if (stream == null || y - size * 1.5 < MARGIN) {
                if (stream != null) { stream.close(); }
                var page = new PDPage(PDRectangle.A4);
                document.addPage(page);
                stream = new PDPageContentStream(document, page);
                y = PDRectangle.A4.getHeight() - MARGIN;
            }
            Bidi bidi = new Bidi(value, Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT);
            String visual = value;
            if (!bidi.isLeftToRight()) {
                int[] points = value.codePoints().toArray();
                Object[] symbols = new Object[points.length];
                byte[] levels = new byte[points.length];
                int offset = 0;
                for (int i = 0; i < points.length; i++) {
                    symbols[i] = new String(Character.toChars(points[i]));
                    levels[i] = (byte) bidi.getLevelAt(offset);
                    offset += Character.charCount(points[i]);
                }
                Bidi.reorderVisually(levels, 0, symbols, 0, symbols.length);
                StringBuilder ordered = new StringBuilder();
                for (Object symbol : symbols) { ordered.append(symbol); }
                visual = ordered.toString();
            }
            float x = bidi.baseIsLeftToRight() ? MARGIN
                    : PDRectangle.A4.getWidth() - MARGIN - font.getStringWidth(visual) * size / 1000;
            COSDictionary properties = new COSDictionary();
            properties.setString(COSName.ACTUAL_TEXT, value);
            stream.beginMarkedContent(COSName.getPDFName("Span"), PDPropertyList.create(properties));
            stream.beginText(); stream.setFont(font, size); stream.newLineAtOffset(x, y);
            stream.showText(visual); stream.endText(); stream.endMarkedContent(); y -= size * 1.5f;
        }
        @Override
    public void close() throws IOException { if (stream != null) { stream.close(); } }
    }
}
