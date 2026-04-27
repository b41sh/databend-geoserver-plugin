package org.geotools.data.databend;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.Locale;
import java.util.Map;
import org.geotools.api.feature.simple.SimpleFeatureType;
import org.geotools.api.feature.type.AttributeDescriptor;
import org.geotools.api.feature.type.GeometryDescriptor;
import org.geotools.jdbc.JDBCDataStore;
import org.geotools.jdbc.PreparedFilterToSQL;
import org.geotools.jdbc.PreparedStatementSQLDialect;
import org.geotools.util.factory.Hints;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.io.ParseException;
import org.locationtech.jts.io.WKBReader;
import org.locationtech.jts.io.WKBWriter;
import org.locationtech.jts.io.WKTReader;

public class DatabendDialect extends PreparedStatementSQLDialect {

    public DatabendDialect(JDBCDataStore dataStore) {
        super(dataStore);
    }

    @Override
    public void initializeConnection(Connection cx) throws SQLException {
        super.initializeConnection(cx);
        try (Statement statement = cx.createStatement()) {
            statement.execute("SET geometry_output_format='EWKT'");
        } catch (SQLException e) {
            LOGGER.fine("Unable to set Databend geometry output format to EWKT: " + e.getMessage());
        }
        try {
            cx.setReadOnly(true);
        } catch (SQLException e) {
            LOGGER.fine("Databend JDBC connection does not support read-only mode: " + e.getMessage());
        }
    }

    @Override
    public boolean includeTable(String schemaName, String tableName, Connection cx) throws SQLException {
        if (schemaName == null) {
            return true;
        }
        return !"information_schema".equalsIgnoreCase(schemaName) && !"system".equalsIgnoreCase(schemaName);
    }

    @Override
    public String getNameEscape() {
        return "\"";
    }

    @Override
    public void registerClassToSqlMappings(Map<Class<?>, Integer> mappings) {
        super.registerClassToSqlMappings(mappings);
        mappings.put(Geometry.class, Types.OTHER);
    }

    @Override
    public void registerSqlTypeToClassMappings(Map<Integer, Class<?>> mappings) {
        super.registerSqlTypeToClassMappings(mappings);
        mappings.put(Types.OTHER, Geometry.class);
    }

    @Override
    public void registerSqlTypeNameToClassMappings(Map<String, Class<?>> mappings) {
        super.registerSqlTypeNameToClassMappings(mappings);
        mappings.put("Geometry", Geometry.class);
        mappings.put("GEOMETRY", Geometry.class);
        mappings.put("Point", Point.class);
        mappings.put("POINT", Point.class);
    }

    @Override
    public Integer getGeometrySRID(String schemaName, String tableName, String columnName, Connection cx)
            throws SQLException {
        return null;
    }

    @Override
    public String getGeometryTypeName(Integer type) {
        return "Geometry";
    }

    @Override
    public Class<?> getMapping(ResultSet columnMetaData, Connection cx) throws SQLException {
        String typeName = columnMetaData.getString("TYPE_NAME");
        if (typeName != null && typeName.toUpperCase().startsWith("GEOMETRY")) {
            return Geometry.class;
        }
        return super.getMapping(columnMetaData, cx);
    }

    @Override
    public void encodeGeometryEnvelope(String tableName, String geometryColumn, StringBuffer sql) {
        sql.append("ST_ENVELOPE(");
        encodeColumnName(null, geometryColumn, sql);
        sql.append(")");
    }

    @Override
    public Envelope decodeGeometryEnvelope(ResultSet rs, int column, Connection cx) throws SQLException, IOException {
        Geometry geometry = decodeGeometry(rs.getObject(column), new GeometryFactory());
        return geometry != null ? geometry.getEnvelopeInternal() : null;
    }

    @Override
    public Geometry decodeGeometryValue(
            GeometryDescriptor descriptor,
            ResultSet rs,
            String column,
            GeometryFactory factory,
            Connection cx,
            Hints hints)
            throws IOException, SQLException {
        return decodeGeometry(rs.getObject(column), factory);
    }

    @Override
    public Geometry decodeGeometryValue(
            GeometryDescriptor descriptor,
            ResultSet rs,
            int column,
            GeometryFactory factory,
            Connection cx,
            Hints hints)
            throws IOException, SQLException {
        return decodeGeometry(rs.getObject(column), factory);
    }

    public void encodeGeometryValue(Geometry value, int dimension, int srid, Class binding, StringBuffer sql)
            throws IOException {
        appendGeometryConstructor(sql, value.toText(), srid > 0 ? srid : value.getSRID());
    }

    @Override
    public void prepareGeometryValue(
            Class<? extends Geometry> gClass, int dimension, int srid, Class binding, StringBuffer sql) {
        appendGeometryConstructor(sql, "?", srid);
    }

    @Override
    public void setGeometryValue(Geometry g, int dimension, int srid, Class binding, PreparedStatement ps, int column)
            throws SQLException {
        if (g == null) {
            ps.setNull(column, Types.VARCHAR);
            return;
        }
        ps.setString(column, g.toText());
    }

    @Override
    public boolean isLimitOffsetSupported() {
        return true;
    }

    @Override
    public void applyLimitOffset(StringBuffer sql, int limit, int offset) {
        if (limit >= 0) {
            sql.append(" LIMIT ").append(limit);
        }
        if (offset > 0) {
            sql.append(" OFFSET ").append(offset);
        }
    }

    @Override
    public PreparedFilterToSQL createPreparedFilterToSQL() {
        return new DatabendFilterToSQL(this);
    }

    @Override
    public void encodePostColumnCreateTable(AttributeDescriptor att, StringBuffer sql) {}

    @Override
    public void postCreateTable(String schemaName, SimpleFeatureType featureType, Connection cx) throws SQLException {}

    Geometry decodeGeometry(Object value, GeometryFactory factory) throws IOException {
        if (value == null) {
            return null;
        }

        WKBReader wkbReader = new WKBReader(factory);
        if (value instanceof byte[] bytes) {
            try {
                return wkbReader.read(bytes);
            } catch (ParseException e) {
                throw new IOException("Failed to decode Databend geometry WKB", e);
            }
        }

        if (value instanceof String text) {
            String normalized = text.trim();
            try {
                if (looksLikeHexWkb(normalized)) {
                    return wkbReader.read(fromHex(normalized));
                }
                return parseWktLikeGeometry(normalized, factory);
            } catch (ParseException e) {
                throw new IOException("Failed to decode Databend geometry text", e);
            }
        }

        throw new IOException(
                "Unsupported Databend geometry payload: " + value.getClass().getName());
    }

    static boolean looksLikeHexWkb(String text) {
        return text != null && text.length() >= 2 && text.length() % 2 == 0 && text.matches("(?i)[0-9a-f]+");
    }

    static void appendGeometryConstructor(StringBuffer sql, String wktExpression, int srid) {
        if (srid > 0) {
            sql.append("ST_SETSRID(ST_GEOMETRYFROMWKT(")
                    .append(wktExpression)
                    .append("), ")
                    .append(srid)
                    .append(")");
        } else {
            sql.append("ST_GEOMETRYFROMWKT(").append(wktExpression).append(")");
        }
    }

    static Geometry parseWktLikeGeometry(String text, GeometryFactory factory) throws ParseException, IOException {
        if (!looksLikeEwkt(text)) {
            return new WKTReader(factory).read(text);
        }

        int separator = text.indexOf(';');
        String sridText = text.substring(5, separator).trim();
        String wkt = text.substring(separator + 1).trim();

        Geometry geometry = new WKTReader(factory).read(wkt);
        try {
            geometry.setSRID(Integer.parseInt(sridText));
        } catch (NumberFormatException e) {
            throw new IOException("Failed to decode Databend EWKT SRID: " + text, e);
        }
        return geometry;
    }

    static boolean looksLikeEwkt(String text) {
        if (text == null) {
            return false;
        }
        String normalized = text.trim().toUpperCase(Locale.ROOT);
        return normalized.startsWith("SRID=") && normalized.contains(";");
    }

    static byte[] fromHex(String text) {
        int len = text.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(text.charAt(i), 16) << 4) + Character.digit(text.charAt(i + 1), 16));
        }
        return data;
    }

    static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString().toUpperCase(Locale.ROOT);
    }
}
