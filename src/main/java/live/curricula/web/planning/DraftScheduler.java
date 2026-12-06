package live.curricula.web.planning;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Deterministic, minute-based allocation. Scientific relationships never impose an order. */
public final class DraftScheduler {
    private DraftScheduler() {}
    public record Session(int weekday, int minutes) {}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    public record Task(String id, int minutes, String type, Boolean allowSplit) {
        public Task(String id, int minutes) { this(id, minutes, null, null); }
        boolean atomic() {
            if (Boolean.TRUE.equals(allowSplit)) return false;
            String activity = type == null ? "" : type.strip().toLowerCase(Locale.ROOT);
            return Set.of("test", "exam", "assessment", "examination").contains(activity)
                    || Set.of("test", "exam", "assessment", "examination").contains(id.toLowerCase(Locale.ROOT));
        }
    }
    public record Slot(LocalDate date, int minutes) {}
    public record Allocation(String taskId, LocalDate date, int minutes) {}
    public record Request(LocalDate start, LocalDate end, LocalDate exam, List<Session> sessions,
                          List<LocalDate> excluded, List<Task> tasks, List<Allocation> locked) {}
    public record Result(int available, int allocated, List<Slot> slots,
                         List<Allocation> allocations, List<Task> unscheduled, List<String> warnings) {}

    public static Result generate(Request r) {
        if (r == null || r.start == null || r.end == null || r.end.isBefore(r.start) || r.start.getYear()<1900 || r.end.getYear()>2200
                || ChronoUnit.DAYS.between(r.start,r.end)>730 || r.sessions==null || r.tasks==null
                || r.sessions.size()>35 || r.tasks.size()>500 || r.excluded==null || r.excluded.size()>731
                || r.locked==null || r.locked.size()>5000) throw new IllegalArgumentException("Invalid calendar or plan size");
        if (r.exam!=null && !r.exam.isAfter(r.start)) throw new IllegalArgumentException("Exam must follow course start");
        LocalDate end=r.exam!=null && !r.exam.isAfter(r.end)?r.exam.minusDays(1):r.end;
        Map<Integer,Integer> weekdays=new HashMap<>();
        for(Session s:r.sessions) {
            if(s==null || s.weekday<1 || s.weekday>7 || s.minutes<1 || s.minutes>720)
                throw new IllegalArgumentException("Invalid teaching session");
            if(weekdays.merge(s.weekday,s.minutes,Integer::sum)>720) throw new IllegalArgumentException("Daily teaching time exceeds 12 hours");
        }
        var excluded=new HashSet<>(r.excluded);
        var remaining=new LinkedHashMap<LocalDate,Integer>();
        var slots=new ArrayList<Slot>();
        for(LocalDate d=r.start; !d.isAfter(end); d=d.plusDays(1)) {
            int m=weekdays.getOrDefault(d.getDayOfWeek().getValue(),0);
            if(m>0 && !excluded.contains(d)){remaining.put(d,m);slots.add(new Slot(d,m));}
        }
        var demand=new LinkedHashMap<String,Integer>();
        var byId=new HashMap<String,Task>();
        for(Task t:r.tasks) {
            if(t==null || t.id==null || t.id.isBlank() || t.id.length()>100 || t.minutes<1 || t.minutes>24000
                    || demand.putIfAbsent(t.id,t.minutes)!=null) throw new IllegalArgumentException("Invalid or duplicate task");
            byId.put(t.id,t);
        }
        var allocations=new ArrayList<Allocation>();
        var warnings=new ArrayList<String>();
        for(Allocation a:r.locked) {
            if(a==null || a.taskId==null || a.date==null || a.minutes<1 || a.minutes>720)
                throw new IllegalArgumentException("Invalid locked lesson");
            int capacity=remaining.getOrDefault(a.date,0), needed=demand.getOrDefault(a.taskId,0);
            if(a.minutes>capacity || a.minutes>needed) {
                warnings.add("Locked lesson "+a.taskId+" on "+a.date+" exceeds current capacity or task demand.");
                continue;
            }
            if (byId.get(a.taskId).atomic() && a.minutes != needed) {
                warnings.add("Assessment " + a.taskId + " needs a single period of " + needed + " minutes.");
                continue;
            }
            remaining.put(a.date,capacity-a.minutes);
            demand.put(a.taskId,needed-a.minutes);
            allocations.add(a);
        }
        var unscheduled=new ArrayList<Task>();
        for(var task:demand.entrySet()) {
            int needed=task.getValue();
            for(var slot:remaining.entrySet()) {
                if(needed==0) break;
                if (byId.get(task.getKey()).atomic() && slot.getValue() < needed) continue;
                int minutes=Math.min(needed,slot.getValue());
                if(minutes==0) continue;
                allocations.add(new Allocation(task.getKey(),slot.getKey(),minutes));
                slot.setValue(slot.getValue()-minutes);needed-=minutes;
            }
            if(needed>0) {
                Task original=byId.get(task.getKey());
                unscheduled.add(new Task(task.getKey(),needed,original.type(),original.allowSplit()));
                if (original.atomic()) warnings.add("Assessment " + original.id() + " needs an uninterrupted " + needed + "-minute period.");
            }
        }
        allocations.sort(Comparator.comparing(Allocation::date));
        return new Result(slots.stream().mapToInt(Slot::minutes).sum(),
                allocations.stream().mapToInt(Allocation::minutes).sum(),List.copyOf(slots),
                List.copyOf(allocations),List.copyOf(unscheduled),List.copyOf(warnings));
    }
}
