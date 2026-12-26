package tn.pfa.smart_reclamation.service;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import tn.pfa.smart_reclamation.dto.StatisticsReport;
import tn.pfa.smart_reclamation.dto.StatisticsReport.*;
import tn.pfa.smart_reclamation.enums.*;
import tn.pfa.smart_reclamation.security.*;

@Service
public class StatisticsService {
    public enum Period { TODAY, LAST_7, LAST_30, MONTH, YEAR, CUSTOM }

    private final NamedParameterJdbcTemplate db;
    private final StaffAuthorizationService accounts;

    public StatisticsService(NamedParameterJdbcTemplate db, StaffAuthorizationService accounts) {
        this.db=db;
        this.accounts=accounts;
    }

    private static final String FILTER = """
         where (:category is null or r.category=:category)
           and (:priority is null or r.priority=:priority)
           and (:status is null or r.status=:status)
        """;
    private static final String SCOPE = FILTER+" and (:employee is null or r.assigned_employee_id=:employee) ";
    private static final String COHORT = SCOPE+" and r.created_at>=:start and r.created_at<:end ";
    private static final String ANALYSES = """
         from ai_analyses a join reclamations r on r.id=a.reclamation_id
        """+SCOPE+" and a.created_at>=:start and a.created_at<:end ";

    @Transactional(readOnly=true)
    @PreAuthorize(RolePolicy.ADMIN)
    public StatisticsReport report(String username, Period period, LocalDate from, LocalDate to,
            Category category, Priority priority, ReclamationStatus status, Long employeeId) {
        accounts.requireAdmin(username);
        var now=LocalDateTime.now();
        var today=now.toLocalDate();
        if (period!=Period.CUSTOM) {
            to=today;
            from=switch (period) {
                case TODAY -> today;
                case LAST_7 -> today.minusDays(6);
                case LAST_30 -> today.minusDays(29);
                case MONTH -> today.withDayOfMonth(1);
                case YEAR -> today.withDayOfYear(1);
                default -> throw new IllegalArgumentException();
            };
        }
        if (from==null || to==null || from.getYear()<1001 || to.isAfter(today) || from.isAfter(to)
                || ChronoUnit.DAYS.between(from,to)>=366 || employeeId!=null && employeeId<=0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Période ou employé invalide.");
        var params=new HashMap<String,Object>();
        params.put("category",category==null?null:category.name());
        params.put("priority",priority==null?null:priority.name());
        params.put("status",status==null?null:status.name());
        params.put("employee",employeeId);
        params.put("start",from.atStartOfDay());
        params.put("end",to.equals(today)?now:to.plusDays(1).atStartOfDay());
        params.put("now",now);
        long days=ChronoUnit.DAYS.between(from,to)+1;
        String unit=days<=31?"DAY":days<=120?"WEEK":"MONTH";
        return new StatisticsReport(from,to,now,ZoneId.systemDefault().getId(),unit,overview(params),
                trends(params,from,to,unit),counts("r.category"," from reclamations r "+COHORT,params),
                counts("r.status"," from reclamations r "+COHORT,params),
                counts("r.priority"," from reclamations r "+COHORT,params),team(params),analyses(params));
    }

    private Map<String,Object> overview(Map<String,Object> p) {
        return db.queryForMap("""
            with cohort as (
              select r.id,r.created_at,r.status,r.priority,r.assigned_employee_id,
                r.status in ('NEW','IN_PROGRESS','WAITING') as active,
                min(case when h.new_status='IN_PROGRESS' then h.changed_at end) as taken,
                min(case when h.new_status='RESOLVED' then h.changed_at end) as solved
              from reclamations r left join reclamation_history h on h.reclamation_id=r.id
                and (h.event_type='STATUS_CHANGED' or (h.event_type is null and h.old_status<>h.new_status))
                and h.changed_at>=r.created_at and h.changed_at<=:now
            """+COHORT+"""
              group by r.id
            ), durations as (
              select timestampdiff(microsecond,created_at,solved)/1000000 as seconds_elapsed,
                row_number() over(order by timestampdiff(microsecond,created_at,solved)) as pos,
                count(*) over() as n from cohort where solved is not null
            )
            select count(*) as total, count(solved) as resolved,
              count(case when status='CLOSED' then 1 end) as closed,
              count(case when active then 1 end) as active,
              count(case when assigned_employee_id is null then 1 end) as unassigned,
              count(case when priority in ('HIGH','CRITICAL') then 1 end) as urgent,
              100.0*count(solved)/nullif(count(*),0) as resolutionRate,
              avg(timestampdiff(microsecond,created_at,taken))/1000000 as firstSeconds,
              (select avg(seconds_elapsed) from durations) as meanSeconds,
              (select avg(seconds_elapsed) from durations where pos between floor((n+1)/2) and floor((n+2)/2)) as medianSeconds,
              count(case when active and created_at<date_sub(:now,interval 3 day) then 1 end) as over3,
              count(case when active and created_at<date_sub(:now,interval 7 day) then 1 end) as over7,
              count(case when active and created_at<date_sub(:now,interval 30 day) then 1 end) as over30
            from cohort
            """,p);
    }

    private List<Trend> trends(Map<String,Object> p,LocalDate start,LocalDate end,String unit) {
        var buckets=new TreeMap<LocalDate,long[]>();
        for (LocalDate d=start; !d.isAfter(end); d=switch(unit) {
            case "DAY" -> d.plusDays(1);
            case "WEEK" -> d.plusWeeks(1);
            default -> d.withDayOfMonth(1).plusMonths(1);
        }) buckets.put(d,new long[3]);
        db.query("""
            select date(r.created_at),count(*),0,0 from reclamations r
            """+COHORT+"""
            group by date(r.created_at)
            union all
            select date(h.changed_at),0,sum(h.new_status='RESOLVED'),sum(h.new_status='CLOSED')
            from reclamation_history h join reclamations r on r.id=h.reclamation_id
            """+SCOPE+"""
              and h.changed_at>=:start and h.changed_at<:end and h.new_status in ('RESOLVED','CLOSED')
              and (h.event_type='STATUS_CHANGED' or (h.event_type is null and h.old_status<>h.new_status))
            group by date(h.changed_at)
            """,p,rs->{
                long[] values=buckets.floorEntry(rs.getDate(1).toLocalDate()).getValue();
                for (int i=0;i<3;i++) values[i]+=rs.getLong(i+2);
            });
        return buckets.entrySet().stream().map(e->new Trend(e.getKey(),e.getValue()[0],
                e.getValue()[1],e.getValue()[2])).toList();
    }

    private List<Map<String,Object>> team(Map<String,Object> p) {
        return db.queryForList("""
            select u.id,u.full_name as name,case when u.enabled then 1 else 0 end as enabledCount,coalesce(c.assigned,0) as assigned,coalesce(c.active,0) as active,
              coalesce(h.resolved,0) as resolved,h.meanSeconds
            from app_users u left join (
              select r.assigned_employee_id,count(*) as assigned,
                sum(r.status in ('NEW','IN_PROGRESS','WAITING')) as active from reclamations r
            """+FILTER+"""
              group by r.assigned_employee_id
            ) c on c.assigned_employee_id=u.id left join (
              select h.changed_by_id,count(distinct r.id) as resolved,
                avg(timestampdiff(microsecond,r.created_at,h.changed_at))/1000000 as meanSeconds
              from reclamation_history h join reclamations r on h.reclamation_id=r.id
            """+FILTER+"""
                and h.new_status='RESOLVED' and h.changed_at>=:start and h.changed_at<:end
                and h.changed_at>=r.created_at
                and (h.event_type='STATUS_CHANGED' or (h.event_type is null and h.old_status<>h.new_status))
              group by h.changed_by_id
            ) h on h.changed_by_id=u.id
            where u.role='EMPLOYEE' and (:employee is null or u.id=:employee)
            order by u.full_name,u.id
            """,p);
    }

    private Analysis analyses(Map<String,Object> p) {
        var totals=db.queryForMap("""
            select count(*) as total,count(distinct a.reclamation_id) as claims,
              count(case when a.job_state='COMPLETED' then 1 end) as completed,
              count(case when a.job_state='FAILED' then 1 end) as failed,
              count(case when a.job_state in ('PENDING','RUNNING') then 1 end) as pending,
              count(a.accepted_at) as accepted,avg(a.duration_ms) as meanMs,
              coalesce(sum(f.positive),0) as positive,coalesce(sum(f.negative),0) as negative
            from ai_analyses a join reclamations r on r.id=a.reclamation_id left join (
              select analysis_id,sum(useful=1) as positive,sum(useful=0) as negative
              from ai_suggestion_feedback group by analysis_id
            ) f on f.analysis_id=a.id
            """+SCOPE+" and a.created_at>=:start and a.created_at<:end",p);
        var providers=db.queryForList("""
            select a.provider,count(*) as volume,avg(a.duration_ms) as meanMs,
              100.0*sum(a.job_state='FAILED')/nullif(sum(a.job_state in ('COMPLETED','FAILED')),0) as failureRate
            """+ANALYSES+" group by a.provider",p);
        return new Analysis(totals,providers,counts("a.sentiment",ANALYSES,p),
                counts("a.priority_suggestion",ANALYSES,p));
    }

    private Map<String,Long> counts(String field,String source,Map<String,Object> p) {
        var values=new LinkedHashMap<String,Long>();
        db.query("select "+field+",count(*)"+source+" and "+field+" is not null group by "+field,
                p,rs->{ values.put(rs.getString(1),rs.getLong(2)); });
        return values;
    }
}
