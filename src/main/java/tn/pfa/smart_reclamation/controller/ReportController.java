package tn.pfa.smart_reclamation.controller;

import java.io.IOException;
import java.security.Principal;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.Semaphore;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.pfa.smart_reclamation.enums.*;

import tn.pfa.smart_reclamation.service.*;
import tn.pfa.smart_reclamation.service.StatisticsService.Period;
import tn.pfa.smart_reclamation.service.ReportService.Type;

@RestController
@RequestMapping("/api/admin/reports")
public class ReportController {
    private final StatisticsService stats;
    private final ReportService reports;
    private final PdfExportService pdf;
    private final ExcelExportService excel;
    private final Semaphore slot=new Semaphore(1);

    public ReportController(StatisticsService stats,ReportService reports,PdfExportService pdf,ExcelExportService excel) {
        this.stats=stats;
        this.reports=reports;
        this.pdf=pdf;
        this.excel=excel;
    }
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<?> error(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("message",ex.getReason()));
    }
    private String label(Object value) { return value==null?"Tous":value.toString(); }

    @GetMapping("/{format:preview|pdf|excel}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> get(Principal principal,@PathVariable String format,@RequestParam Type type,
            @RequestParam(defaultValue="LAST_30") Period period,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required=false) Category category,@RequestParam(required=false) Priority priority,
            @RequestParam(required=false) ReclamationStatus status,@RequestParam(required=false) Long employeeId) throws IOException {
        var data=stats.report(principal.getName(),period,from,to,category,priority,status,employeeId);
        if(employeeId!=null && data.employees().isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Employé inconnu.");
        var report=reports.build(type,data,"Catégorie : "+label(category)+"   /   Statut : "+label(status)+
            "   /   Priorité : "+label(priority)+"   /   Employé : "+label(employeeId));
        var response=ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate());
        if(format.equals("preview"))return response.body(report);
        if(!slot.tryAcquire())throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Export en cours. Réessayez.");
        try {
            boolean isPdf=format.equals("pdf");
            String name="rapport-"+type.name().toLowerCase(java.util.Locale.ROOT)+"-"+data.from()+"-"+data.to()+(isPdf?".pdf":".xlsx");
            return response.header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(name).build().toString())
                .contentType(isPdf?MediaType.APPLICATION_PDF:MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(isPdf?pdf.export(report):excel.export(report));
        } finally {slot.release();}
    }
}