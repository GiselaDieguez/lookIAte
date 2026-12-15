package ar.edu.uai.lia.lookiate.security.permission;

import ar.edu.uai.lia.lookiate.model.Permission;

import java.util.List;

/** Catálogo de permisos simples del sistema (las hojas del Composite). */
public final class Permissions {

    public static final String ARMARIO_GESTIONAR = "ARMARIO_GESTIONAR";
    public static final String OUTFIT_GESTIONAR = "OUTFIT_GESTIONAR";
    public static final String IA_GENERAR = "IA_GENERAR";
    public static final String EXPLORAR_INTERACTUAR = "EXPLORAR_INTERACTUAR";
    public static final String PERFIL_GESTIONAR = "PERFIL_GESTIONAR";
    public static final String USUARIOS_GESTIONAR = "USUARIOS_GESTIONAR";
    public static final String GRUPOS_GESTIONAR = "GRUPOS_GESTIONAR";
    public static final String AUDITORIA_VER = "AUDITORIA_VER";
    public static final String BITACORA_VER = "BITACORA_VER";
    public static final String REPORTES_VER = "REPORTES_VER";
    public static final String BACKUP_GESTIONAR = "BACKUP_GESTIONAR";

    /** Grupos que crea la app al iniciar. */
    public static final String GROUP_CLIENTE = "grupo-cliente";
    public static final String GROUP_SEGURIDAD = "grupo-seguridad";
    public static final String GROUP_AUDITORIA = "grupo-auditoria";
    public static final String GROUP_ADMINISTRADOR = "grupo-administrador";

    private Permissions() {
    }

    public static List<Permission> catalog() {
        return List.of(
                new Permission(ARMARIO_GESTIONAR, "Gestionar armario", "Cargar, editar y borrar prendas"),
                new Permission(OUTFIT_GESTIONAR, "Gestionar outfits", "Armar, editar, borrar y publicar outfits"),
                new Permission(IA_GENERAR, "Generar con IA", "Pedir looks a la IA"),
                new Permission(EXPLORAR_INTERACTUAR, "Interactuar en Explorar",
                        "Dar Me gusta y guardar outfits públicos"),
                new Permission(PERFIL_GESTIONAR, "Gestionar perfil", "Editar perfil y suscripción"),
                new Permission(USUARIOS_GESTIONAR, "Administrar usuarios",
                        "Alta, baja, perfiles y blanqueo de contraseña"),
                new Permission(GRUPOS_GESTIONAR, "Administrar grupos", "Alta, baja y armado de grupos de permisos"),
                new Permission(AUDITORIA_VER, "Ver auditoría", "Consultar el historial de cambios"),
                new Permission(BITACORA_VER, "Ver bitácora", "Consultar la bitácora de ingresos y eventos"),
                new Permission(REPORTES_VER, "Ver reportes", "Consultar reportes e indicadores"),
                new Permission(BACKUP_GESTIONAR, "Gestionar backups", "Generar y restaurar copias de seguridad"));
    }
}
