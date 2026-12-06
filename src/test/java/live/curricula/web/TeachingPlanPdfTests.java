package live.curricula.web;

import live.curricula.web.planning.TeachingPlanPdf;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;

class TeachingPlanPdfTests {
    @Test void searchableUnicodeAndMultiPageOutput() throws Exception {
        var rows=IntStream.rangeClosed(1,80).mapToObj(i->new TeachingPlanPdf.Row(
                "2026-12-09","Matematică și informatică","Lecția "+i,60,
                "Explică relația dintre funcții și algoritmi.","Funcții; Algoritmi","Matematică")).toList();
        var bytes=TeachingPlanPdf.render(new TeachingPlanPdf.Plan("Plan anual — Informatică",
                "Clasa a IX-a","2026–2027","80 h","Calendar orientativ",rows));
        assertEquals("%PDF", new String(bytes,0,4,java.nio.charset.StandardCharsets.US_ASCII));
        try(var pdf=Loader.loadPDF(bytes)){
            assertTrue(pdf.getNumberOfPages()>1);
            var text=new PDFTextStripper().getText(pdf);
            assertTrue(text.contains("Plan anual — Informatică"));
            assertTrue(text.contains("Lecția 80"));
            assertTrue(text.contains("Cross-curricular: Matematică"));
            assertTrue(text.contains("Explică relația dintre funcții și algoritmi."));
        }
    }
    @Test void annualPlanRepeatsHeadingsInLandscapeAndRetainsRomanianText() throws Exception {
        var rows = IntStream.rangeClosed(1, 80).mapToObj(index -> new TeachingPlanPdf.AnnualRow(
                "Măsurare", "Compară două măsurători", "Activitatea " + index, 1,
                "Săptămâna " + index, "Consolidare")).toList();
        var plan = new TeachingPlanPdf.AnnualPlan("ro", "Școala Gimnazială", "Ștefania Mureșan",
                "Informatică", "IX", "2026–2027", "", 3, 108, 80, true, rows);
        try (var pdf = Loader.loadPDF(TeachingPlanPdf.renderAnnual(plan))) {
            assertTrue(pdf.getNumberOfPages() > 2);
            var stripper = new PDFTextStripper();
            for (int page = 1; page <= pdf.getNumberOfPages(); page++) {
                assertTrue(pdf.getPage(page - 1).getMediaBox().getWidth() > pdf.getPage(page - 1).getMediaBox().getHeight());
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String text = java.text.Normalizer.normalize(stripper.getText(pdf), java.text.Normalizer.Form.NFKC);
                assertTrue(text.contains("Conținuturi și activități"));
                if (page == 1) {
                    assertTrue(text.contains("Ștefania Mureșan"));
                    assertTrue(text.contains("PROIECT"));
                }
                if (page == pdf.getNumberOfPages()) assertTrue(text.contains("Activitatea 80"));
            }
        }
        var english = new TeachingPlanPdf.AnnualPlan("en", "", "", "", "", "2026–2027",
                "", 2, 0, 0, true, List.of());
        try (var pdf = Loader.loadPDF(TeachingPlanPdf.renderAnnual(english))) {
            assertTrue(new PDFTextStripper().getText(pdf).contains("Annual teaching plan · DRAFT"));
        }
    }

    @Test void emptyAndInvalidPlans() throws Exception {
        try(var pdf=Loader.loadPDF(TeachingPlanPdf.render(new TeachingPlanPdf.Plan("Course","","","","",List.of())))){
            assertTrue(new PDFTextStripper().getText(pdf).contains("No lessons have been added."));
        }
        assertThrows(IllegalArgumentException.class,()->TeachingPlanPdf.render(
                new TeachingPlanPdf.Plan("Course","","","","",List.of(new TeachingPlanPdf.Row("","Unit","Lesson",-1,"","","")))));
    }
}
