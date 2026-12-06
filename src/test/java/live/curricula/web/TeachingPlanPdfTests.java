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
    @Test void emptyAndInvalidPlans() throws Exception {
        try(var pdf=Loader.loadPDF(TeachingPlanPdf.render(new TeachingPlanPdf.Plan("Course","","","","",List.of())))){
            assertTrue(new PDFTextStripper().getText(pdf).contains("No lessons have been added."));
        }
        assertThrows(IllegalArgumentException.class,()->TeachingPlanPdf.render(
                new TeachingPlanPdf.Plan("Course","","","","",List.of(new TeachingPlanPdf.Row("","Unit","Lesson",-1,"","","")))));
    }
}
