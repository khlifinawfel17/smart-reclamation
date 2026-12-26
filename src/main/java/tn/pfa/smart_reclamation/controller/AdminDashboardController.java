package tn.pfa.smart_reclamation.controller;

import java.security.Principal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.pfa.smart_reclamation.ai.AiConfig;
import tn.pfa.smart_reclamation.security.StaffAuthorizationService;

@RestController
public class AdminDashboardController {
    private final JdbcTemplate db;
    private final StaffAuthorizationService accounts;
    private final AiConfig ai;

    public AdminDashboardController(JdbcTemplate db, StaffAuthorizationService accounts, AiConfig ai) {
        this.db = db;
        this.accounts = accounts;
        this.ai = ai;
    }

    @GetMapping("/api/admin/dashboard")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Map<String,Object> dashboard(Principal principal) {
        accounts.requireAdmin(principal.getName());
        var result = new LinkedHashMap<String,Object>();
        var today = LocalDate.now();
        result.put("zone", java.time.ZoneId.systemDefault().getId());
        result.put("totals", db.queryForMap("""
            select count(*) as total, count(case when assigned_employee_id is null then 1 end) as unassigned,
              count(case when priority in ('HIGH','CRITICAL') then 1 end) as urgent,
              (select count(*) from clients) as clients,
              (select count(*) from app_users where role='EMPLOYEE' and enabled=1) as employees
            from reclamations
            """));
        result.put("status", counts("select status,count(*) from reclamations group by status"));
        result.put("priority", counts("select priority,count(*) from reclamations group by priority"));
        result.put("category", counts("select category,count(*) from reclamations group by category"));
        var days = new LinkedHashMap<String,Long>();
        for (int i=6; i>=0; i--) days.put(today.minusDays(i).toString(),0L);
        db.query("""
            select date(created_at),count(*) from reclamations where created_at>=? and created_at<?
            group by date(created_at)
            """, rs -> { days.put(rs.getString(1),rs.getLong(2)); }, today.minusDays(6),today.plusDays(1));
        result.put("days",days);
        result.put("events", db.queryForList("""
            select r.reference,h.event_type as kind,h.new_status as status,h.changed_at as occurred,u.full_name as author
            from reclamation_history h join reclamations r on r.id=h.reclamation_id
            join app_users u on u.id=h.changed_by_id
            where h.event_type in ('CREATED','ASSIGNED','REASSIGNED','STATUS_CHANGED')
            order by h.changed_at desc,h.id desc limit 8
            """));
        result.put("team",db.queryForList("""
            select u.full_name as name,u.enabled,
              (select count(*) from reclamations r where r.assigned_employee_id=u.id
                and r.status in ('NEW','IN_PROGRESS','WAITING')) as workload,
              (select count(distinct h.reclamation_id) from reclamation_history h where h.changed_by_id=u.id
                and h.event_type='STATUS_CHANGED' and h.new_status='RESOLVED'
                and h.changed_at>=? and h.changed_at<?) as resolved
            from app_users u where u.role='EMPLOYEE' order by u.full_name,u.id limit 8
            """,today.minusDays(6),today.plusDays(1)));
        result.put("available",ai.available());
        result.put("analyses",db.queryForMap("""
            select count(*) as total,count(case when job_state in ('PENDING','RUNNING') then 1 end) as pending,
              count(case when job_state='COMPLETED' then 1 end) as completed,
              count(case when job_state='FAILED' then 1 end) as failed,
              count(case when provider='LLM' then 1 end) as ollama,
              count(case when provider='RULE_BASED' then 1 end) as fallback
            from ai_analyses
            """));
        return result;
    }

    private Map<String,Long> counts(String sql) {
        var values = new LinkedHashMap<String,Long>();
        db.query(sql, rs -> { values.put(rs.getString(1),rs.getLong(2)); });
        return values;
    }
}
