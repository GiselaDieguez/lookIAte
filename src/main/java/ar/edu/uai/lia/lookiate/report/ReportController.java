package ar.edu.uai.lia.lookiate.report;

import ar.edu.uai.lia.lookiate.audit.Activity;
import ar.edu.uai.lia.lookiate.audit.LogActivity;
import ar.edu.uai.lia.lookiate.report.dto.ActivityReport;
import ar.edu.uai.lia.lookiate.report.dto.UsageReport;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/** Reportes. Exigen REPORTES_VER (SecurityConfig). */
@RestController
@RequestMapping("/admin/reports")
public class ReportController {

    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/activity")
    public ActivityReport activity(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.activity(from, to);
    }

    @GetMapping("/usage")
    public UsageReport usage() {
        return reports.usage();
    }

    @LogActivity(Activity.REPORTE_EXPORTADO)
    @GetMapping("/usage/csv")
    public ResponseEntity<byte[]> usageCsv() {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(ReportService.csvFileName()).build().toString())
                .body(reports.usageCsv().getBytes(StandardCharsets.UTF_8));
    }
}
