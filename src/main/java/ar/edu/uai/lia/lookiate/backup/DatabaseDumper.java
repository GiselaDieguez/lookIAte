package ar.edu.uai.lia.lookiate.backup;

import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Deque;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Copia y restaura las tablas de la base con JDBC, sin herramientas externas (pg_dump no está
 * disponible en Render). Funciona igual con PostgreSQL y con H2.
 *
 * <p>Formato del archivo (.zip):
 * <ul>
 *   <li>manifest.json: versión del formato, fecha, motor de base y, por tabla, columnas con su
 *       tipo JDBC, cantidad de filas y hash SHA-256 de sus datos;</li>
 *   <li>data/&lt;tabla&gt;.json: las filas como listas de valores, en el orden de las columnas.</li>
 * </ul>
 *
 * <p>No se copian ni se restauran el catálogo de backups ni la bitácora: la bitácora es
 * de solo agregado y tiene que conservar también lo que pasó después del backup
 * (incluida la propia restauración).
 */
@Component
public class DatabaseDumper {

    static final int FORMAT_VERSION = 1;
    static final String MANIFEST = "manifest.json";
    static final String DATA_DIR = "data/";
    public static final Set<String> EXCLUDED_TABLES = Set.of("backups", "bitacora");

    private final DataSource dataSource;
    private final JsonMapper json = JsonMapper.builder().build();

    public DatabaseDumper(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public record TableSummary(String name, int columns, long rows) {
    }

    /** Escribe el backup completo en el stream (zip). Devuelve las tablas copiadas. */
    public List<TableSummary> export(OutputStream out) throws IOException, SQLException {
        List<TableSummary> summaries = new ArrayList<>();
        try (Connection c = dataSource.getConnection();
             ZipOutputStream zip = new ZipOutputStream(out)) {
            c.setReadOnly(true);
            List<Map<String, Object>> tablesManifest = new ArrayList<>();
            for (Table table : tables(c)) {
                List<Map<String, Object>> columns = new ArrayList<>();
                List<List<Object>> rows = new ArrayList<>();
                try (Statement st = c.createStatement();
                     ResultSet rs = st.executeQuery("SELECT * FROM " + quote(c, table.name()))) {
                    ResultSetMetaData md = rs.getMetaData();
                    for (int i = 1; i <= md.getColumnCount(); i++) {
                        Map<String, Object> col = new LinkedHashMap<>();
                        col.put("name", md.getColumnName(i));
                        col.put("type", md.getColumnType(i));
                        columns.add(col);
                    }
                    while (rs.next()) {
                        List<Object> row = new ArrayList<>(md.getColumnCount());
                        for (int i = 1; i <= md.getColumnCount(); i++) {
                            row.add(read(rs, i, md.getColumnType(i)));
                        }
                        rows.add(row);
                    }
                }
                byte[] data = json.writeValueAsBytes(rows);
                zip.putNextEntry(new ZipEntry(DATA_DIR + table.name().toLowerCase(Locale.ROOT) + ".json"));
                zip.write(data);
                zip.closeEntry();

                Map<String, Object> t = new LinkedHashMap<>();
                t.put("name", table.name().toLowerCase(Locale.ROOT));
                t.put("columns", columns);
                t.put("rows", rows.size());
                t.put("sha256", sha256(data));
                tablesManifest.add(t);
                summaries.add(new TableSummary(table.name().toLowerCase(Locale.ROOT), columns.size(), rows.size()));
            }
            Map<String, Object> manifest = new LinkedHashMap<>();
            manifest.put("format", FORMAT_VERSION);
            manifest.put("app", "lookIAte");
            manifest.put("createdAt", Instant.now().toString());
            manifest.put("database", c.getMetaData().getDatabaseProductName());
            manifest.put("tables", tablesManifest);
            zip.putNextEntry(new ZipEntry(MANIFEST));
            zip.write(json.writeValueAsBytes(manifest));
            zip.closeEntry();
        }
        return summaries;
    }

    /** Contenido leído y comprobado de un archivo de backup. */
    public record Content(Map<String, Object> manifest, Map<String, List<List<Object>>> data,
                          List<TableSummary> tables) {
        public long totalRows() {
            return tables.stream().mapToLong(TableSummary::rows).sum();
        }
    }

    /**
     * Lee el zip y comprueba que esté completo: manifiesto válido, un archivo de datos por
     * tabla, hash y cantidad de filas iguales a los del manifiesto.
     *
     * @throws BackupException con el motivo si algo no coincide.
     */
    @SuppressWarnings("unchecked")
    public Content read(InputStream in) throws IOException {
        Map<String, byte[]> entries = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entries.put(entry.getName(), zip.readAllBytes());
            }
        }
        byte[] manifestBytes = entries.get(MANIFEST);
        if (manifestBytes == null) {
            throw new BackupException("El archivo no es un backup de LookIAte (falta manifest.json)");
        }
        Map<String, Object> manifest;
        try {
            manifest = json.readValue(manifestBytes, Map.class);
        } catch (RuntimeException e) {
            throw new BackupException("El manifiesto del backup está dañado");
        }
        if (!"lookIAte".equals(manifest.get("app"))
                || !(manifest.get("format") instanceof Number n) || n.intValue() != FORMAT_VERSION) {
            throw new BackupException("Formato de backup no soportado");
        }
        Map<String, List<List<Object>>> data = new LinkedHashMap<>();
        List<TableSummary> tables = new ArrayList<>();
        for (Map<String, Object> t : (List<Map<String, Object>>) manifest.get("tables")) {
            String name = (String) t.get("name");
            byte[] bytes = entries.get(DATA_DIR + name + ".json");
            if (bytes == null) {
                throw new BackupException("Faltan los datos de la tabla " + name);
            }
            if (!sha256(bytes).equals(t.get("sha256"))) {
                throw new BackupException("Los datos de la tabla " + name + " no coinciden con su hash");
            }
            List<List<Object>> rows = json.readValue(bytes, List.class);
            if (rows.size() != ((Number) t.get("rows")).intValue()) {
                throw new BackupException("La tabla " + name + " no tiene la cantidad de filas esperada");
            }
            data.put(name, rows);
            tables.add(new TableSummary(name, ((List<?>) t.get("columns")).size(), rows.size()));
        }
        return new Content(manifest, data, tables);
    }

    /**
     * Reemplaza los datos de la base por los del backup, en una sola transacción: si algo
     * falla no cambia nada. Borra en orden inverso a las claves foráneas e inserta en orden.
     */
    @SuppressWarnings("unchecked")
    public void restore(Content content) throws SQLException {
        try (Connection c = dataSource.getConnection()) {
            boolean autoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                List<Table> current = tables(c);
                Map<String, Table> byName = new HashMap<>();
                current.forEach(t -> byName.put(t.name().toLowerCase(Locale.ROOT), t));
                for (String name : content.data().keySet()) {
                    if (!byName.containsKey(name)) {
                        throw new BackupException("La tabla " + name + " del backup no existe en la base actual");
                    }
                }
                for (int i = current.size() - 1; i >= 0; i--) {
                    try (Statement st = c.createStatement()) {
                        st.executeUpdate("DELETE FROM " + quote(c, current.get(i).name()));
                    }
                }
                Map<String, Map<String, Object>> manifestTables = new HashMap<>();
                for (Map<String, Object> t : (List<Map<String, Object>>) content.manifest().get("tables")) {
                    manifestTables.put((String) t.get("name"), t);
                }
                for (Table table : current) {
                    String key = table.name().toLowerCase(Locale.ROOT);
                    if (content.data().containsKey(key)) {
                        insert(c, table, (List<Map<String, Object>>) manifestTables.get(key).get("columns"),
                                content.data().get(key));
                    }
                }
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(autoCommit);
            }
        }
    }

    private void insert(Connection c, Table table, List<Map<String, Object>> columns, List<List<Object>> rows)
            throws SQLException {
        if (rows.isEmpty()) {
            return;
        }
        Map<String, String> currentColumns = table.columns();
        List<String> names = new ArrayList<>();
        for (Map<String, Object> col : columns) {
            String actual = currentColumns.get(((String) col.get("name")).toLowerCase(Locale.ROOT));
            if (actual == null) {
                throw new BackupException("La columna " + col.get("name") + " de la tabla "
                        + table.name().toLowerCase(Locale.ROOT) + " no existe en la base actual");
            }
            names.add(quote(c, actual));
        }
        String sql = "INSERT INTO " + quote(c, table.name()) + " (" + String.join(", ", names) + ") VALUES ("
                + String.join(", ", java.util.Collections.nCopies(names.size(), "?")) + ")";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            int pending = 0;
            for (List<Object> row : rows) {
                for (int i = 0; i < columns.size(); i++) {
                    int type = ((Number) columns.get(i).get("type")).intValue();
                    write(ps, i + 1, type, row.get(i));
                }
                ps.addBatch();
                if (++pending == 500) {
                    ps.executeBatch();
                    pending = 0;
                }
            }
            if (pending > 0) {
                ps.executeBatch();
            }
        }
    }

    /** Valor de la columna en un formato que se puede guardar en JSON y volver a leer. */
    private static Object read(ResultSet rs, int i, int type) throws SQLException {
        return switch (type) {
            case Types.TIMESTAMP -> {
                Timestamp ts = rs.getTimestamp(i);
                yield ts == null ? null : ts.toLocalDateTime().toString();
            }
            case Types.TIMESTAMP_WITH_TIMEZONE -> {
                OffsetDateTime odt = rs.getObject(i, OffsetDateTime.class);
                yield odt == null ? null : odt.toString();
            }
            case Types.DATE -> {
                Date d = rs.getDate(i);
                yield d == null ? null : d.toLocalDate().toString();
            }
            case Types.TIME -> {
                Time t = rs.getTime(i);
                yield t == null ? null : t.toLocalTime().toString();
            }
            case Types.BINARY, Types.VARBINARY, Types.LONGVARBINARY, Types.BLOB -> {
                byte[] b = rs.getBytes(i);
                yield b == null ? null : Base64.getEncoder().encodeToString(b);
            }
            case Types.CLOB, Types.NCLOB, Types.LONGVARCHAR, Types.LONGNVARCHAR -> rs.getString(i);
            case Types.NUMERIC, Types.DECIMAL -> {
                BigDecimal bd = rs.getBigDecimal(i);
                yield bd == null ? null : bd.toPlainString();
            }
            case Types.OTHER -> {
                Object o = rs.getObject(i);
                yield o == null ? null : o.toString();
            }
            default -> rs.getObject(i);
        };
    }

    private static void write(PreparedStatement ps, int i, int type, Object v) throws SQLException {
        if (v == null) {
            ps.setNull(i, type);
            return;
        }
        switch (type) {
            case Types.TIMESTAMP -> ps.setTimestamp(i, Timestamp.valueOf(LocalDateTime.parse(v.toString())));
            case Types.TIMESTAMP_WITH_TIMEZONE -> ps.setObject(i, OffsetDateTime.parse(v.toString()));
            case Types.DATE -> ps.setDate(i, Date.valueOf(LocalDate.parse(v.toString())));
            case Types.TIME -> ps.setTime(i, Time.valueOf(LocalTime.parse(v.toString())));
            case Types.BINARY, Types.VARBINARY, Types.LONGVARBINARY, Types.BLOB ->
                    ps.setBytes(i, Base64.getDecoder().decode(v.toString()));
            case Types.NUMERIC, Types.DECIMAL -> ps.setBigDecimal(i, new BigDecimal(v.toString()));
            case Types.BIGINT -> ps.setLong(i, ((Number) v).longValue());
            case Types.INTEGER, Types.SMALLINT, Types.TINYINT -> ps.setInt(i, ((Number) v).intValue());
            case Types.REAL -> ps.setFloat(i, ((Number) v).floatValue());
            case Types.FLOAT, Types.DOUBLE -> ps.setDouble(i, ((Number) v).doubleValue());
            case Types.BOOLEAN, Types.BIT -> ps.setBoolean(i, (Boolean) v);
            case Types.OTHER -> ps.setObject(i, v, Types.OTHER);
            default -> ps.setObject(i, v);
        }
    }

    /** Tabla con sus columnas (nombre en minúscula → nombre real). */
    private record Table(String name, Map<String, String> columns) {
    }

    /** Tablas del esquema actual, ordenadas de modo que cada una va después de las que referencia. */
    private List<Table> tables(Connection c) throws SQLException {
        DatabaseMetaData meta = c.getMetaData();
        String catalog = c.getCatalog();
        String schema = c.getSchema();
        Map<String, Table> tables = new TreeMap<>();
        try (ResultSet rs = meta.getTables(catalog, schema, "%", new String[]{"TABLE"})) {
            while (rs.next()) {
                String name = rs.getString("TABLE_NAME");
                if (!EXCLUDED_TABLES.contains(name.toLowerCase(Locale.ROOT))) {
                    tables.put(name, new Table(name, new HashMap<>()));
                }
            }
        }
        Map<String, Set<String>> dependsOn = new HashMap<>();
        for (Table t : tables.values()) {
            try (ResultSet rs = meta.getColumns(catalog, schema, t.name(), "%")) {
                while (rs.next()) {
                    String col = rs.getString("COLUMN_NAME");
                    t.columns().put(col.toLowerCase(Locale.ROOT), col);
                }
            }
            Set<String> refs = new LinkedHashSet<>();
            try (ResultSet rs = meta.getImportedKeys(catalog, schema, t.name())) {
                while (rs.next()) {
                    String ref = rs.getString("PKTABLE_NAME");
                    if (!ref.equals(t.name()) && tables.containsKey(ref)) {
                        refs.add(ref);
                    }
                }
            }
            dependsOn.put(t.name(), refs);
        }
        // Orden topológico (Kahn): primero las tablas que no referencian a ninguna otra.
        List<Table> ordered = new ArrayList<>();
        Map<String, Integer> pending = new HashMap<>();
        dependsOn.forEach((t, refs) -> pending.put(t, refs.size()));
        Deque<String> ready = new ArrayDeque<>();
        pending.forEach((t, n) -> {
            if (n == 0) {
                ready.add(t);
            }
        });
        while (!ready.isEmpty()) {
            String t = ready.poll();
            ordered.add(tables.get(t));
            dependsOn.forEach((other, refs) -> {
                if (refs.contains(t) && pending.merge(other, -1, Integer::sum) == 0) {
                    ready.add(other);
                }
            });
        }
        if (ordered.size() != tables.size()) {
            throw new BackupException("Hay referencias circulares entre tablas: no se puede ordenar la restauración");
        }
        return ordered;
    }

    private static String quote(Connection c, String identifier) throws SQLException {
        String q = c.getMetaData().getIdentifierQuoteString();
        q = q == null || q.isBlank() ? "" : q.trim();
        return q + identifier.replace(q.isEmpty() ? "\u0000" : q, q + q) + q;
    }

    public static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
