package ar.edu.uai.lia.lookiate.backup;

import ar.edu.uai.lia.lookiate.audit.Activity;
import ar.edu.uai.lia.lookiate.audit.BitacoraService;
import ar.edu.uai.lia.lookiate.backup.dto.BackupView;
import ar.edu.uai.lia.lookiate.backup.dto.VerificationResult;
import ar.edu.uai.lia.lookiate.model.BackupRecord;
import ar.edu.uai.lia.lookiate.repository.BackupRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

/**
 * Gestión de backups (T07): catálogo en la base y archivos físicos en una carpeta
 * (app.backup.dir). Generar, verificar, descargar, importar, restaurar y eliminar.
 */
@Service
public class BackupService {

    private static final Logger log = LoggerFactory.getLogger(BackupService.class);
    private static final DateTimeFormatter FILE_TS =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneId.of("America/Argentina/Buenos_Aires"));
    static final String SYSTEM = "Sistema";

    private final BackupRepository repository;
    private final DatabaseDumper dumper;
    private final BitacoraService bitacora;
    private final Path dir;
    private final int retention;
    private final Clock clock = Clock.systemUTC();

    public BackupService(BackupRepository repository, DatabaseDumper dumper, BitacoraService bitacora,
                         @Value("${app.backup.dir:backups}") String dir,
                         @Value("${app.backup.retention:7}") int retention) {
        this.repository = repository;
        this.dumper = dumper;
        this.bitacora = bitacora;
        this.dir = Path.of(dir).toAbsolutePath().normalize();
        this.retention = retention;
    }

    public List<BackupView> list() {
        return repository.findAll().stream()
                .sorted(Comparator.comparing(BackupRecord::getCreatedAt).reversed())
                .map(r -> BackupView.of(r, Files.isRegularFile(file(r))))
                .toList();
    }

    /** Genera un backup completo y lo agrega al catálogo. */
    public synchronized BackupView create(BackupType type, String actor) {
        Instant now = clock.instant();
        String name = "lookiate-" + FILE_TS.format(now) + "-" + type.name().toLowerCase() + ".zip";
        BackupRecord record = new BackupRecord(name, type, now, actor);
        Path target = file(record);
        try {
            Files.createDirectories(dir);
            Path tmp = Files.createTempFile(dir, "backup-", ".tmp");
            List<DatabaseDumper.TableSummary> tables;
            try (OutputStream out = Files.newOutputStream(tmp)) {
                tables = dumper.export(out);
            }
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            record.setTableCount(tables.size());
            record.setRowCount(tables.stream().mapToLong(DatabaseDumper.TableSummary::rows).sum());
            record.setSizeBytes(Files.size(target));
            record.setSha256(DatabaseDumper.sha256(Files.readAllBytes(target)));
        } catch (IOException | SQLException e) {
            log.error("No se pudo generar el backup", e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "No se pudo generar el backup: " + e.getMessage());
        }
        repository.save(record);
        bitacora.record(Activity.BACKUP_CREADO, null, actor,
                record.getType().getLabel() + " · " + name + " · " + record.getRowCount() + " filas");
        return BackupView.of(record, true);
    }

    /** Comprueba el hash del archivo y que su contenido esté completo. */
    public VerificationResult verify(String id) {
        BackupRecord record = find(id);
        VerificationResult result = check(record);
        record.setLastVerifiedAt(clock.instant());
        record.setLastVerificationOk(result.ok());
        repository.save(record);
        return result;
    }

    /**
     * Restaura la base desde un backup. Antes lo verifica y genera un backup del estado
     * actual (tipo "Previo a una restauración"), por si hay que volver atrás.
     */
    public synchronized VerificationResult restore(String id, String actor) {
        BackupRecord record = find(id);
        VerificationResult check = check(record);
        if (!check.ok()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede restaurar: " + check.message());
        }
        create(BackupType.PRE_RESTAURACION, actor);
        try (InputStream in = Files.newInputStream(file(record))) {
            dumper.restore(dumper.read(in));
        } catch (BackupException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede restaurar: " + e.getMessage());
        } catch (IOException | SQLException e) {
            log.error("Falló la restauración del backup {}", record.getFileName(), e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "La restauración falló y no se cambió nada: " + e.getMessage());
        }
        record.setLastRestoredAt(clock.instant());
        record.setLastRestoredBy(actor);
        repository.save(record);
        bitacora.record(Activity.BACKUP_RESTAURADO, null, actor, record.getFileName());
        return check;
    }

    /** Agrega al catálogo un backup subido (por ejemplo, una copia guardada fuera del servidor). */
    public BackupView importFile(InputStream in, String actor) {
        Instant now = clock.instant();
        String name = "lookiate-" + FILE_TS.format(now) + "-importado.zip";
        BackupRecord record = new BackupRecord(name, BackupType.IMPORTADO, now, actor);
        Path target = file(record);
        try {
            Files.createDirectories(dir);
            Path tmp = Files.createTempFile(dir, "import-", ".tmp");
            Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
            DatabaseDumper.Content content;
            try (InputStream data = Files.newInputStream(tmp)) {
                content = dumper.read(data);
            } catch (BackupException e) {
                Files.deleteIfExists(tmp);
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
            }
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            record.setTableCount(content.tables().size());
            record.setRowCount(content.totalRows());
            record.setSizeBytes(Files.size(target));
            record.setSha256(DatabaseDumper.sha256(Files.readAllBytes(target)));
            record.setLastVerifiedAt(now);
            record.setLastVerificationOk(true);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se pudo leer el archivo: " + e.getMessage());
        }
        repository.save(record);
        bitacora.record(Activity.BACKUP_IMPORTADO, null, actor, name);
        return BackupView.of(record, true);
    }

    /** Archivo físico para descargar. */
    public Path download(String id) {
        BackupRecord record = find(id);
        Path path = file(record);
        if (!Files.isRegularFile(path)) {
            throw new ResponseStatusException(HttpStatus.GONE, "El archivo del backup ya no está en el servidor");
        }
        return path;
    }

    public String fileName(String id) {
        return find(id).getFileName();
    }

    public void delete(String id, String actor) {
        BackupRecord record = find(id);
        try {
            Files.deleteIfExists(file(record));
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo borrar el archivo");
        }
        repository.delete(id);
        bitacora.record(Activity.BACKUP_ELIMINADO, null, actor, record.getFileName());
    }

    /** Backup automático + política de retención (se conservan los últimos N automáticos). */
    public void automatic() {
        create(BackupType.AUTOMATICO, SYSTEM);
        List<BackupRecord> automatic = repository.findAll().stream()
                .filter(r -> r.getType() == BackupType.AUTOMATICO)
                .sorted(Comparator.comparing(BackupRecord::getCreatedAt).reversed())
                .toList();
        automatic.stream().skip(Math.max(retention, 1)).forEach(old -> delete(old.getId(), SYSTEM));
    }

    private VerificationResult check(BackupRecord record) {
        Path path = file(record);
        if (!Files.isRegularFile(path)) {
            return new VerificationResult(false, "El archivo ya no está en el servidor", List.of());
        }
        try {
            byte[] bytes = Files.readAllBytes(path);
            if (record.getSha256() != null && !record.getSha256().equals(DatabaseDumper.sha256(bytes))) {
                return new VerificationResult(false, "El archivo fue modificado o está dañado (el hash no coincide)",
                        List.of());
            }
            DatabaseDumper.Content content = dumper.read(new java.io.ByteArrayInputStream(bytes));
            List<VerificationResult.TableCount> tables = content.tables().stream()
                    .map(t -> new VerificationResult.TableCount(t.name(), t.rows())).toList();
            return new VerificationResult(true,
                    "Backup íntegro: " + tables.size() + " tablas, " + content.totalRows() + " filas", tables);
        } catch (BackupException e) {
            return new VerificationResult(false, e.getMessage(), List.of());
        } catch (IOException e) {
            return new VerificationResult(false, "No se pudo leer el archivo: " + e.getMessage(), List.of());
        }
    }

    private BackupRecord find(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Backup no encontrado"));
    }

    private Path file(BackupRecord record) {
        return dir.resolve(record.getFileName());
    }
}
