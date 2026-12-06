package live.curricula.web;

import live.curricula.web.planning.DraftScheduler;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static live.curricula.web.planning.DraftScheduler.*;

class DraftSchedulerTests {
    private final LocalDate first=LocalDate.of(2026,9,7);
    @Test void capacityAndExclusions() {
        var result=generate(new Request(first,first.plusDays(20),null,List.of(new Session(1,180)),
                List.of(first.plusDays(7)),List.of(new Task("a",400)),List.of()));
        assertEquals(360,result.available());assertEquals(360,result.allocated());
        assertEquals(40,result.unscheduled().getFirst().minutes());
    }
    @Test void locksAndExam() {
        var result=generate(new Request(first,first.plusDays(20),first.plusDays(7),List.of(new Session(1,180)),
                List.of(),List.of(new Task("a",90),new Task("b",120)),List.of(new Allocation("b",first,60))));
        assertEquals(180,result.available());assertEquals(180,result.allocated());
        assertEquals(30,result.unscheduled().getFirst().minutes());
        assertTrue(result.allocations().contains(new Allocation("b",first,60)));
    }
    @Test void assessmentsWaitForAWholePeriodAndReportAnUnfitAssessment() {
        var result = generate(new Request(first,first.plusDays(2),null,
                List.of(new Session(1,50), new Session(2,40), new Session(3,50)), List.of(),
                List.of(new Task("prior",40), new Task("assessment",50), new Task("long-test",60,"Test",false)),
                List.of(new Allocation("assessment",first,10))));
        assertTrue(result.allocations().contains(new Allocation("assessment",first.plusDays(2),50)));
        assertEquals(1, result.allocations().stream().filter(a -> a.taskId().equals("assessment")).count());
        assertEquals(60, result.unscheduled().getFirst().minutes());
        assertTrue(result.warnings().stream().anyMatch(w -> w.contains("uninterrupted 60-minute period")));
    }

    @Test void rejectsDuplicates() {
        assertThrows(IllegalArgumentException.class,()->generate(new Request(first,first,null,List.of(),
                List.of(),List.of(new Task("a",1),new Task("a",1)),List.of())));
    }
}
