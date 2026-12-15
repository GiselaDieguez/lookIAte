package ar.edu.uai.lia.lookiate.report;

import ar.edu.uai.lia.lookiate.audit.Activity;
import ar.edu.uai.lia.lookiate.audit.AuditModule;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.report.dto.ActivityReport;
import ar.edu.uai.lia.lookiate.report.dto.UsageReport;
import ar.edu.uai.lia.lookiate.repository.ReportRepository;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Reportes de gestión (REPORTES_VER). Las fechas son días de Argentina. */
@Service
public class ReportService {

    static final ZoneId ZONE = ZoneId.of("America/Argentina/Buenos_Aires");
    static final int MAX_DAYS = 92;
    private static final Set<Activity> AI = Set.of(Activity.GENERACION_OUTFIT_IA,
            Activity.ALTERNATIVA_OUTFIT_IA, Activity.CONSULTA_ESTILISTA);
    private static final Set<Activity> FAILED_LOGIN = Set.of(Activity.LOGIN_FALLIDO,
            Activity.LOGIN_CUENTA_DESACTIVADA);
    private static final DateTimeFormatter CSV_DATE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZONE);

    private final ReportRepository reports;
    private final UserRepository users;

    public ReportService(ReportRepository reports, UserRepository users) {
        this.reports = reports;
        this.users = users;
    }

    /** Actividad entre from y to (ambos incluidos). Sin fechas: los últimos 14 días. */
    public ActivityReport activity(LocalDate from, LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now(ZONE);
        LocalDate start = from != null ? from : end.minusDays(13);
        if (start.isAfter(end)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La fecha desde no puede ser posterior a la fecha hasta");
        }
        if (ChronoUnit.DAYS.between(start, end) >= MAX_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Elegí un período de hasta " + MAX_DAYS + " días");
        }
        Map<LocalDate, long[]> perDay = new TreeMap<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            perDay.put(d, new long[4]);
        }
        Map<AuditModule, Long> perModule = new EnumMap<>(AuditModule.class);
        long[] totals = new long[4];
        for (var e : reports.activityBetween(start.atStartOfDay(ZONE).toInstant(),
                end.plusDays(1).atStartOfDay(ZONE).toInstant())) {
            perModule.merge(e.activity().getModule(), 1L, Long::sum);
            int column = column(e.activity());
            if (column >= 0) {
                perDay.get(e.occurredAt().atZone(ZONE).toLocalDate())[column]++;
                totals[column]++;
            }
        }
        List<ActivityReport.Day> days = perDay.entrySet().stream()
                .map(en -> day(en.getKey(), en.getValue())).toList();
        List<ActivityReport.ModuleCount> modules = perModule.entrySet().stream()
                .sorted(Map.Entry.<AuditModule, Long>comparingByValue().reversed())
                .map(en -> new ActivityReport.ModuleCount(en.getKey().name(), en.getKey().getLabel(), en.getValue()))
                .toList();
        return new ActivityReport(start, end, days, day(null, totals), modules);
    }

    /** Usuarios y uso de la app, ordenado por cantidad de prendas. */
    public UsageReport usage() {
        Map<String, Long> garments = reports.garmentsByUser();
        Map<String, ReportRepository.OutfitTotals> outfits = reports.outfitsByUser();
        Map<String, Instant> lastLogin = reports.lastActivityByUser(Activity.LOGIN);
        var none = new ReportRepository.OutfitTotals(0, 0, 0);
        List<UsageReport.Row> rows = new ArrayList<>();
        for (User u : users.findAll()) {
            var o = outfits.getOrDefault(u.getUserId(), none);
            rows.add(new UsageReport.Row(u.getUserId(), u.getUserName(), u.getEmail(),
                    u.getSubscriptionType() == null ? "FREE" : u.getSubscriptionType(),
                    !Boolean.FALSE.equals(u.getIsActive()), u.getProfileNames(),
                    u.getCreatedAt() == null ? null : u.getCreatedAt().toInstant(),
                    garments.getOrDefault(u.getUserId(), 0L), o.outfits(), o.publicOutfits(), o.likes(),
                    lastLogin.get(u.getUserId())));
        }
        rows.sort(Comparator.comparingLong(UsageReport.Row::garments).reversed()
                .thenComparing(r -> r.email() == null ? "" : r.email()));
        var summary = new UsageReport.Summary(rows.size(),
                rows.stream().filter(UsageReport.Row::active).count(),
                rows.stream().filter(r -> "PREMIUM".equalsIgnoreCase(r.plan())).count(),
                rows.stream().mapToLong(UsageReport.Row::garments).sum(),
                rows.stream().mapToLong(UsageReport.Row::outfits).sum(),
                rows.stream().mapToLong(UsageReport.Row::publicOutfits).sum(),
                rows.stream().mapToLong(UsageReport.Row::likes).sum());
        return new UsageReport(Instant.now(), summary, rows);
    }

    /** El reporte de uso en CSV (separado por ";" y con BOM, para abrirlo directo en Excel). */
    public String usageCsv() {
        StringBuilder csv = new StringBuilder("﻿");
        csv.append("Nombre;Email;Plan;Activo;Perfiles;Alta;Prendas;Outfits;Outfits públicos;Me gusta;Último ingreso\n");
        for (var r : usage().users()) {
            csv.append(String.join(";", cell(r.userName()), cell(r.email()), cell(r.plan()),
                    r.active() ? "Sí" : "No", cell(String.join(", ", r.profiles())), date(r.createdAt()),
                    String.valueOf(r.garments()), String.valueOf(r.outfits()), String.valueOf(r.publicOutfits()),
                    String.valueOf(r.likes()), date(r.lastLogin()))).append('\n');
        }
        return csv.toString();
    }

    private static int column(Activity a) {
        if (a == Activity.LOGIN) return 0;
        if (FAILED_LOGIN.contains(a)) return 1;
        if (AI.contains(a)) return 2;
        if (a == Activity.REGISTRO) return 3;
        return -1;
    }

    private static ActivityReport.Day day(LocalDate date, long[] c) {
        return new ActivityReport.Day(date, c[0], c[1], c[2], c[3]);
    }

    private static String date(Instant i) {
        return i == null ? "" : CSV_DATE.format(i);
    }

    /** Evita romper columnas y que Excel interprete fórmulas (=, +, -, @). */
    static String cell(String value) {
        if (value == null) return "";
        String v = value.replace("\r", " ").replace("\n", " ");
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) v = "'" + v;
        if (v.contains(";") || v.contains("\"")) v = "\"" + v.replace("\"", "\"\"") + "\"";
        return v;
    }

    static String csvFileName() {
        return "lookiate-reporte-usuarios-" + LocalDate.now(ZONE).toString().toLowerCase(Locale.ROOT) + ".csv";
    }
}
