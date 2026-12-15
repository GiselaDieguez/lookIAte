package ar.edu.uai.lia.lookiate.audit;

import static ar.edu.uai.lia.lookiate.audit.AuditModule.*;
import static ar.edu.uai.lia.lookiate.audit.Criticality.*;

/** Catálogo de actividades que quedan en la bitácora (T06a). */
public enum Activity {
    // Seguridad: inicios y cierres de sesión, contraseñas.
    LOGIN("Inicio de sesión", SEGURIDAD, BAJA),
    LOGIN_FALLIDO("Inicio de sesión fallido", SEGURIDAD, ALTA),
    LOGIN_CUENTA_DESACTIVADA("Intento de ingreso con cuenta desactivada", SEGURIDAD, ALTA),
    LOGOUT("Cierre de sesión", SEGURIDAD, BAJA),
    REGISTRO("Registro de cuenta", SEGURIDAD, MEDIA),
    CAMBIO_CONTRASENA("Cambio de contraseña", SEGURIDAD, MEDIA),
    RECUPERACION_SOLICITADA("Pedido de código de recuperación", SEGURIDAD, MEDIA),
    RECUPERACION_COMPLETADA("Contraseña recuperada con código", SEGURIDAD, MEDIA),
    RECUPERACION_FALLIDA("Código de recuperación inválido", SEGURIDAD, ALTA),
    // Administración.
    ALTA_USUARIO("Alta de usuario", ADMINISTRACION, MEDIA),
    ESTADO_USUARIO("Activación o desactivación de usuario", ADMINISTRACION, ALTA),
    PERFILES_USUARIO("Cambio de perfiles de usuario", ADMINISTRACION, ALTA),
    BLANQUEO_CONTRASENA("Blanqueo de contraseña", ADMINISTRACION, ALTA),
    RESTAURACION_USUARIO("Restauración de una versión anterior de usuario", ADMINISTRACION, ALTA),
    ALTA_GRUPO("Alta de grupo de permisos", ADMINISTRACION, ALTA),
    MODIFICACION_GRUPO("Modificación de grupo de permisos", ADMINISTRACION, ALTA),
    BAJA_GRUPO("Baja de grupo de permisos", ADMINISTRACION, ALTA),
    REPORTE_EXPORTADO("Exportación de reporte con datos de usuarios", ADMINISTRACION, MEDIA),
    // Armario.
    ALTA_PRENDA("Alta de prenda", ARMARIO, BAJA),
    MODIFICACION_PRENDA_IMAGEN("Cambio de foto de prenda", ARMARIO, BAJA),
    MODIFICACION_PRENDA_ETIQUETAS("Corrección de etiquetas de prenda", ARMARIO, BAJA),
    BAJA_PRENDA("Baja de prenda", ARMARIO, MEDIA),
    ALTA_ARMARIO("Alta de armario", ARMARIO, BAJA),
    PRENDA_A_ARMARIO("Prenda agregada a un armario", ARMARIO, BAJA),
    PRENDA_FUERA_DE_ARMARIO("Prenda quitada de un armario", ARMARIO, BAJA),
    // Estilista IA.
    GENERACION_OUTFIT_IA("Generación de outfit con IA", IA, BAJA),
    ALTERNATIVA_OUTFIT_IA("Alternativa de outfit con IA", IA, BAJA),
    CONSULTA_ESTILISTA("Mensaje al estilista IA", IA, BAJA),
    // Outfits.
    ALTA_OUTFIT("Alta de outfit", OUTFITS, BAJA),
    BAJA_OUTFIT("Baja de outfit", OUTFITS, MEDIA),
    FAVORITO_OUTFIT("Outfit marcado como favorito", OUTFITS, BAJA),
    VISIBILIDAD_OUTFIT("Cambio de visibilidad de outfit", OUTFITS, BAJA),
    // Explorar.
    ME_GUSTA_OUTFIT("Me gusta en outfit público", EXPLORAR, BAJA),
    COPIA_OUTFIT("Outfit público guardado", EXPLORAR, BAJA),
    // Perfil.
    MODIFICACION_PERFIL("Modificación de perfil", PERFIL, BAJA),
    CAMBIO_PLAN("Cambio de plan", PERFIL, MEDIA),
    BAJA_CUENTA("Baja de cuenta", PERFIL, ALTA),
    // Resguardo y restauración.
    BACKUP_CREADO("Backup generado", RESGUARDO, MEDIA),
    BACKUP_VERIFICADO("Backup verificado", RESGUARDO, BAJA),
    BACKUP_DESCARGADO("Backup descargado", RESGUARDO, MEDIA),
    BACKUP_IMPORTADO("Backup importado desde un archivo", RESGUARDO, ALTA),
    BACKUP_RESTAURADO("Base de datos restaurada desde un backup", RESGUARDO, ALTA),
    BACKUP_ELIMINADO("Backup eliminado", RESGUARDO, ALTA);

    private final String description;
    private final AuditModule module;
    private final Criticality criticality;

    Activity(String description, AuditModule module, Criticality criticality) {
        this.description = description;
        this.module = module;
        this.criticality = criticality;
    }

    public String getDescription() {
        return description;
    }

    public AuditModule getModule() {
        return module;
    }

    public Criticality getCriticality() {
        return criticality;
    }
}
