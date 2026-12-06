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

    public record AnnualRow(String unit, String objectives, String content, int periods,
                            String date, String observations) {}
    public record AnnualPlan(String language, String school, String teacher, String subject, String group,
                             String year, String syllabus, int weekly, int total, int planned, boolean draft,
                             List<AnnualRow> rows) {}

    private static final float[] COLUMN_WIDTHS = {123, 142, 223, 49, 105, 113};
    private static final PDRectangle LANDSCAPE = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());

    public static byte[] renderAnnual(AnnualPlan plan) throws IOException {
        validateAnnual(plan);
        boolean romanian = "ro".equals(plan.language());
        String title = romanian ? "Planificare calendaristică anuală" : "Annual teaching plan";
        String[] language = romanian
                ? new String[]{"Unitatea de învățământ", "Profesor", "Disciplina", "Clasa", "Anul școlar",
                    "Programa / calificarea", "Ore pe săptămână", "Total ore", "planificate", "PROIECT",
                    "Unitatea de învățare", "Competențe / obiective", "Conținuturi și activități", "Ore",
                    "Săptămâna / data", "Observații", "Profesor: __________________", "Avizat: __________________"}
                : new String[]{"School", "Teacher", "Subject", "Class", "Academic year", "Curriculum / qualification",
                    "Periods per week", "Total periods", "planned", "DRAFT",
                    "Teaching unit", "Competencies / objectives", "Content and activities", "Periods",
                    "Teaching week / date", "Observations", "Teacher: __________________", "Approved: __________________"};
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            PDType0Font regular = font(doc, "DejaVuSans.ttf");
            PDType0Font bold = font(doc, "DejaVuSans-Bold.ttf");
            doc.getDocumentInformation().setTitle(title);
            doc.getDocumentInformation().setCreator("curricula.live");
            try (Layout layout = new Layout(doc, regular, bold, title, LANDSCAPE)) {
                layout.newPage();
                layout.paragraph(title + (plan.draft() ? " · " + language[9] : ""), bold, 21, 28);
                String[] identity = {plan.school(), plan.teacher(), plan.subject(), plan.group(), plan.year(), plan.syllabus()};
                for (int i = 0; i < identity.length; i++) {
                    String value = identity[i] == null || identity[i].isBlank() ? "__________________" : identity[i];
                    layout.paragraph(language[i] + ": " + value, regular, 10, 14);
                }
                layout.paragraph(language[6] + ": " + plan.weekly() + "   ·   " + language[7] + ": " +
                        plan.total() + "   ·   " + plan.planned() + " " + language[8], bold, 10, 17);
                layout.space(8);
                var headings = layout.cells(java.util.Arrays.copyOfRange(language, 10, 16), bold, 8.5f);
                layout.tableLines(headings, 0, headings.stream().mapToInt(List::size).max().orElse(1), true);
                for (AnnualRow row : plan.rows()) {
                    var cells = layout.cells(new String[]{row.unit(), row.objectives(), row.content(),
                            Integer.toString(row.periods()), row.date(), row.observations()}, regular, 8.5f);
                    int lines = cells.stream().mapToInt(List::size).max().orElse(1);
                    for (int start = 0; start < lines;) {
                        int capacity = (int) ((layout.y - BOTTOM - 10) / 12);
                        if (capacity < 1 || (start == 0 && lines <= 25 && capacity < lines)) {
                            layout.newPage();
                            layout.tableLines(headings, 0, headings.stream().mapToInt(List::size).max().orElse(1), true);
                            capacity = (int) ((layout.y - BOTTOM - 10) / 12);
                        }
                        int count = Math.min(capacity, lines - start);
                        layout.tableLines(cells, start, count, false);
                        start += count;
                    }
                }
                layout.ensure(40);
                layout.space(14);
                layout.text(language[16], regular, 10, LEFT, layout.y);
                layout.text(language[17], regular, 10, LEFT + 245, layout.y);
            }
            doc.save(bytes);
            return bytes.toByteArray();
        }
    }

    private static void validateAnnual(AnnualPlan plan) {
        if (plan == null || !List.of("ro", "en").contains(Objects.toString(plan.language(), ""))
                || plan.rows() == null || plan.rows().size() > MAX_ROWS || plan.weekly() < 1 || plan.weekly() > 35
                || plan.total() < 0 || plan.planned() < 0 || plan.planned() > plan.total())
            throw new IllegalArgumentException("Invalid annual teaching plan");
        long count = 0;
        for (String value : new String[]{plan.school(), plan.teacher(), plan.subject(), plan.group(), plan.year(), plan.syllabus()})
            count += length(value, 200);
        for (AnnualRow row : plan.rows()) {
            if (row == null || row.periods() < 1 || row.periods() > 100)
                throw new IllegalArgumentException("Invalid instructional periods");
            for (String value : new String[]{row.unit(), row.objectives(), row.content(), row.date(), row.observations()})
                count += length(value, 12_000);
            if (count > MAX_TEXT) throw new IllegalArgumentException("Teaching plan exceeds PDF size limit");
        }
    }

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
        private final PDRectangle pageSize;
        private PDPageContentStream stream;
        private float y;
        private int page;
        Layout(PDDocument doc, PDType0Font regular, PDType0Font bold, String title) {
            this(doc, regular, bold, title, PDRectangle.A4);
        }
        Layout(PDDocument doc, PDType0Font regular, PDType0Font bold, String title, PDRectangle pageSize) {
            this.doc = doc; this.regular = regular; this.bold = bold; this.title = title; this.pageSize = pageSize;
        }
        void newPage() throws IOException {
            finish();
            if (++page > MAX_PAGES) throw new IllegalArgumentException("PDF exceeds page limit");
            PDPage p = new PDPage(pageSize);
            doc.addPage(p);
            stream = new PDPageContentStream(doc, p);
            y = p.getMediaBox().getHeight() - 48;
            String runningTitle = "curricula.live  /  Teaching plan";
            if (pageSize == LANDSCAPE) runningTitle = page == 1 ? "curricula.live" : title;
            text(runningTitle, bold, 9, LEFT, y);
            y -= 14;
            stream.setStrokingColor(185/255f, 197/255f, 190/255f);
            stream.moveTo(LEFT, y);
            stream.lineTo(pageSize.getWidth() - RIGHT, y);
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
            return wrap(content, f, size, pageSize.getWidth() - LEFT - RIGHT);
        }
        List<String> wrap(String content, PDType0Font f, float size, float max) throws IOException {
            String safe = supported(content, f);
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
        List<List<String>> cells(String[] values, PDType0Font font, float size) throws IOException {
            var cells = new ArrayList<List<String>>();
            for (int i = 0; i < values.length; i++)
                cells.add(wrap(Objects.toString(values[i], ""), font, size, COLUMN_WIDTHS[i] - 12));
            return cells;
        }
        void tableLines(List<List<String>> cells, int offset, int lines, boolean heading) throws IOException {
            float height = 12 * lines + 8;
            float x = LEFT;
            for (int column = 0; column < cells.size(); column++) {
                float width = COLUMN_WIDTHS[column];
                if (heading) {
                    stream.setNonStrokingColor(.92f, .94f, .93f);
                    stream.addRect(x, y - height, width, height);
                    stream.fill();
                }
                stream.setLineWidth(.3f);
                stream.setStrokingColor(.69f, .72f, .70f);
                stream.addRect(x, y - height, width, height);
                stream.stroke();
                var cell = cells.get(column);
                for (int i = 0; i < lines && offset + i < cell.size(); i++)
                    text(cell.get(offset + i), heading ? bold : regular, 8.5f, x + 6, y - 12 - i * 12);
                x += width;
            }
            y -= height;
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
