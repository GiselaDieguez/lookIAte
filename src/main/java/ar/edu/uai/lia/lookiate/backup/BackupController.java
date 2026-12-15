package ar.edu.uai.lia.lookiate.backup;

import ar.edu.uai.lia.lookiate.audit.Activity;
import ar.edu.uai.lia.lookiate.audit.LogActivity;
import ar.edu.uai.lia.lookiate.backup.dto.BackupView;
import ar.edu.uai.lia.lookiate.backup.dto.VerificationResult;
import ar.edu.uai.lia.lookiate.security.AccessGuard;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/** Resguardo y restauración. Todo exige BACKUP_GESTIONAR (SecurityConfig). */
@RestController
@RequestMapping("/admin/backups")
public class BackupController {

    private final BackupService backupService;
    private final AccessGuard accessGuard;

    public BackupController(BackupService backupService, AccessGuard accessGuard) {
        this.backupService = backupService;
        this.accessGuard = accessGuard;
    }

    @GetMapping
    public List<BackupView> list() {
        return backupService.list();
    }

    @PostMapping
    public ResponseEntity<BackupView> create() {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(backupService.create(BackupType.MANUAL, actor()));
    }

    @LogActivity(Activity.BACKUP_VERIFICADO)
    @PostMapping("/{id}/verify")
    public VerificationResult verify(@PathVariable String id) {
        return backupService.verify(id);
    }

    @PostMapping("/{id}/restore")
    public VerificationResult restore(@PathVariable String id) {
        return backupService.restore(id, actor());
    }

    @LogActivity(Activity.BACKUP_DESCARGADO)
    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable String id) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/zip"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(backupService.fileName(id)).build().toString())
                .body(new FileSystemResource(backupService.download(id)));
    }

    /** Sube un .zip generado por LookIAte (por ejemplo, la copia guardada fuera del servidor). */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BackupView> upload(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Elegí un archivo de backup (.zip)");
        }
        try (InputStream in = file.getInputStream()) {
            return ResponseEntity.status(HttpStatus.CREATED).body(backupService.importFile(in, actor()));
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se pudo leer el archivo");
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        backupService.delete(id, actor());
        return ResponseEntity.noContent().build();
    }

    private String actor() {
        return accessGuard.currentUser().getEmail();
    }
}
