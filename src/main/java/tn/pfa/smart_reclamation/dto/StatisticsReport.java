package tn.pfa.smart_reclamation.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record StatisticsReport(LocalDate from, LocalDate to, LocalDateTime observedAt, String zone,
        String granularity, Map<String,Object> overview, List<Trend> trends,
        Map<String,Long> categories, Map<String,Long> statuses, Map<String,Long> priorities,
        List<Map<String,Object>> employees, Analysis ai) {
    public record Trend(LocalDate date, long created, long resolved, long closed) {}
    public record Analysis(Map<String,Object> totals, List<Map<String,Object>> providers,
                           Map<String,Long> sentiments, Map<String,Long> priorities) {}
}
