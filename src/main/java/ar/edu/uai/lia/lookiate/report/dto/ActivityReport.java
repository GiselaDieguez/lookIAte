package ar.edu.uai.lia.lookiate.report.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Reporte de actividad del sistema: una fila por día (para el gráfico), totales del
 * período y cantidad de eventos por módulo.
 */
public record ActivityReport(LocalDate from, LocalDate to, List<Day> days, Day totals, List<ModuleCount> byModule) {

    /** date es null en la fila de totales. */
    public record Day(LocalDate date, long logins, long failedLogins, long aiRequests, long registrations) {
    }

    public record ModuleCount(String module, String label, long count) {
    }
}
