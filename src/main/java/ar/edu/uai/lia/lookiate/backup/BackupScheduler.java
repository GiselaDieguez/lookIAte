package ar.edu.uai.lia.lookiate.backup;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Backup automático diario (por defecto a las 3 de la mañana de Argentina, cuando casi no
 * hay uso). Se configura con app.backup.cron; "-" lo desactiva.
 */
@Configuration
@EnableScheduling
public class BackupScheduler {

    private static final Logger log = LoggerFactory.getLogger(BackupScheduler.class);

    private final BackupService backupService;

    public BackupScheduler(BackupService backupService) {
        this.backupService = backupService;
    }

    @Scheduled(cron = "${app.backup.cron:0 0 3 * * *}", zone = "America/Argentina/Buenos_Aires")
    public void daily() {
        try {
            backupService.automatic();
            log.info("Backup automático generado");
        } catch (RuntimeException e) {
            log.error("Falló el backup automático", e);
        }
    }
}
