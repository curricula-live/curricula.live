package live.curricula.web.planning;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

/** Bounded, stateless PDF rendering of an explicitly requested browser draft. */
public final class TeachingPlanPdf {
    private static final String FONTS = "/net/sf/jasperreports/fonts/dejavu/";
    private static final float LEFT = 43, RIGHT = 43, BOTTOM = 49;
    private static final int MAX_ROWS = 2500, MAX_TEXT = 350_000, MAX_PAGES = 250;

    public record Row(String date, String unit, String lesson, int minutes, String objectives,
                      String concepts, String interdisciplinary) {}
    public record Plan(String title, String identification, String period, String summary,
                       String notice, List<Row> rows) {}

    private TeachingPlanPdf() {}

    public static byte[] render(Plan plan) throws IOException {
        validate(plan);
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            PDType0Font regular = font(doc, "DejaVuSans.ttf");
            PDType0Font bold = font(doc, "DejaVuSans-Bold.ttf");
            doc.getDocumentInformation().setTitle(plan.title());
            doc.getDocumentInformation().setCreator("curricula.live");
            try (Layout layout = new Layout(doc, regular, bold, plan.title())) {
                layout.newPage();
                layout.paragraph(plan.title(), bold, 21, 27);
                layout.paragraph(plan.identification(), regular, 10, 14);
                layout.paragraph(plan.period(), regular, 10, 14);
                layout.space(5);
                layout.paragraph(plan.summary(), bold, 10, 15);
                layout.paragraph(plan.notice(), regular, 10, 14);
                layout.space(12);
                String unit = null;
                for (Row row : plan.rows()) {
                    if (!Objects.equals(unit, row.unit())) {
                        layout.ensure(70);
                        layout.space(6);
                        layout.paragraph(row.unit(), bold, 12, 17);
                        unit = row.unit();
                    }
                    layout.ensure(52);
                    String heading = (row.date() == null || row.date().isBlank() ? "" : row.date() + "  |  ")
                            + row.lesson() + "  |  " + row.minutes() + " min";
                    layout.paragraph(heading, bold, 10, 14);
                    layout.detail("Objectives", row.objectives());
                    layout.detail("Concepts", row.concepts());
                    layout.detail("Cross-curricular", row.interdisciplinary());
                    layout.space(7);
                }
                if (plan.rows().isEmpty()) layout.paragraph("No lessons have been added.", regular, 11, 15);
            }
            doc.save(bytes);
            return bytes.toByteArray();
        }
    }

    private static void validate(Plan plan) {
        if (plan == null || plan.title() == null || plan.title().isBlank()
                || plan.rows() == null || plan.rows().size() > MAX_ROWS)
            throw new IllegalArgumentException("Invalid teaching plan or too many rows");
        long count = 0;
        for (String value : new String[]{plan.title(), plan.identification(), plan.period(), plan.summary(), plan.notice()})
            count += length(value, 4000);
        for (Row row : plan.rows()) {
            if (row == null || row.lesson() == null || row.lesson().isBlank()
                    || row.unit() == null || row.minutes() < 0 || row.minutes() > 24000)
                throw new IllegalArgumentException("Invalid lesson");
            for (String value : new String[]{row.date(), row.unit(), row.lesson(), row.objectives(), row.concepts(), row.interdisciplinary()})
                count += length(value, 12_000);
            if (count > MAX_TEXT) throw new IllegalArgumentException("Teaching plan exceeds PDF size limit");
        }
    }
    private static int length(String value, int max) {
        if (value == null) return 0;
        if (value.length() > max) throw new IllegalArgumentException("PDF field is too long");
        return value.length();
    }
    private static PDType0Font font(PDDocument doc, String name) throws IOException {
        try (InputStream input = TeachingPlanPdf.class.getResourceAsStream(FONTS + name)) {
            if (input == null) throw new IOException("PDF font unavailable");
            return PDType0Font.load(doc, input, true);
        }
    }

    private static final class Layout implements AutoCloseable {
        private final PDDocument doc;
        private final PDType0Font regular, bold;
        private final String title;
        private PDPageContentStream stream;
        private float y;
        private int page;
        Layout(PDDocument doc, PDType0Font regular, PDType0Font bold, String title) {
            this.doc = doc; this.regular = regular; this.bold = bold; this.title = title;
        }
        void newPage() throws IOException {
            finish();
            if (++page > MAX_PAGES) throw new IllegalArgumentException("PDF exceeds page limit");
            PDPage p = new PDPage(PDRectangle.A4);
            doc.addPage(p);
            stream = new PDPageContentStream(doc, p);
            y = p.getMediaBox().getHeight() - 48;
            text("curricula.live  /  Teaching plan", bold, 9, LEFT, y);
            y -= 14;
            stream.setStrokingColor(185/255f, 197/255f, 190/255f);
            stream.moveTo(LEFT, y);
            stream.lineTo(PDRectangle.A4.getWidth() - RIGHT, y);
            stream.stroke();
            y -= 26;
        }
        void finish() throws IOException {
            if (stream == null) return;
            text("curricula.live  |  " + page, regular, 8, LEFT, 27);
            stream.close(); stream = null;
        }
        void ensure(float height) throws IOException { if (y - height < BOTTOM) newPage(); }
        void space(float height) { y -= height; }
        void detail(String name, String value) throws IOException {
            if (value != null && !value.isBlank()) paragraph(name + ": " + value, regular, 9, 13);
        }
        void paragraph(String content, PDType0Font f, float size, float leading) throws IOException {
            if (content == null || content.isBlank()) return;
            for (String line : wrap(content, f, size)) {
                ensure(leading);
                text(line, f, size, LEFT, y);
                y -= leading;
            }
        }
        List<String> wrap(String content, PDType0Font f, float size) throws IOException {
            String safe = supported(content, f);
            float max = PDRectangle.A4.getWidth() - LEFT - RIGHT;
            List<String> lines = new ArrayList<>();
            for (String paragraph : safe.split("\\R", -1)) {
                StringBuilder line = new StringBuilder();
                float width = 0;
                for (String word : paragraph.strip().split("\\s+")) {
                    if (word.isEmpty()) continue;
                    float wordWidth = measure(f, size, word);
                    float spaceWidth = line.isEmpty() ? 0 : measure(f, size, " ");
                    if (width + spaceWidth + wordWidth > max && !line.isEmpty()) {
                        lines.add(line.toString()); line.setLength(0); width = 0; spaceWidth = 0;
                    }
                    if (wordWidth > max) {
                        for (int offset = 0; offset < word.length();) {
                            int cp = word.codePointAt(offset); offset += Character.charCount(cp);
                            String part = new String(Character.toChars(cp));
                            float w = measure(f, size, part);
                            if (width + w > max && !line.isEmpty()) {
                                lines.add(line.toString()); line.setLength(0); width = 0;
                            }
                            line.append(part); width += w;
                        }
                    } else {
                        if (!line.isEmpty()) line.append(' ');
                        line.append(word); width += spaceWidth + wordWidth;
                    }
                }
                lines.add(line.toString());
            }
            return lines;
        }
        private static float measure(PDType0Font font, float size, String s) throws IOException {
            return font.getStringWidth(s) * size / 1000f;
        }
        private static String supported(String content, PDType0Font font) throws IOException {
            StringBuilder output = new StringBuilder();
            for (int offset = 0; offset < content.length();) {
                int cp = content.codePointAt(offset); offset += Character.charCount(cp);
                if (cp == '\n' || cp == '\r') { output.append((char) cp); continue; }
                if (Character.isISOControl(cp)) { output.append(' '); continue; }
                String c = new String(Character.toChars(cp));
                try { font.getStringWidth(c); output.append(c); }
                catch (IllegalArgumentException ex) { output.append('?'); }
            }
            return output.toString();
        }
        void text(String text, PDType0Font font, float size, float x, float baseline) throws IOException {
            if (text.isEmpty()) return;
            stream.beginText();
            stream.setNonStrokingColor(34/255f, 46/255f, 40/255f);
            stream.setFont(font, size);
            stream.newLineAtOffset(x, baseline);
            stream.showText(text);
            stream.endText();
        }
        @Override public void close() throws IOException { finish(); }
    }
}
