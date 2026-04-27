package org.geotools.data.databend;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.junit.jupiter.api.Test;

class DatabendDialectTest {

    @Test
    void hexRoundTripIsStable() {
        byte[] original = new byte[] {0x01, 0x23, (byte) 0xFE, (byte) 0xDC};
        String hex = DatabendDialect.toHex(original);
        assertEquals("0123FEDC", hex);
        assertArrayEquals(original, DatabendDialect.fromHex(hex));
    }

    @Test
    void detectsHexWkbPayloads() {
        assertTrue(DatabendDialect.looksLikeHexWkb("0101000000000000000000F03F0000000000000040"));
    }

    @Test
    void decodesWktGeometryText() throws Exception {
        DatabendDialect dialect = new DatabendDialect(null);
        Point point =
                (Point)
                        dialect.decodeGeometry("POINT (120.1 30.2)", new GeometryFactory());
        assertEquals(new Coordinate(120.1, 30.2), point.getCoordinate());
    }

    @Test
    void decodesEwktGeometryText() throws Exception {
        DatabendDialect dialect = new DatabendDialect(null);
        Point point =
                (Point)
                        dialect.decodeGeometry("SRID=4326;POINT (120.1 30.2)", new GeometryFactory());
        assertEquals(new Coordinate(120.1, 30.2), point.getCoordinate());
        assertEquals(4326, point.getSRID());
    }

    @Test
    void initializeConnectionSetsGeometryOutputFormat() throws Exception {
        DatabendDialect dialect = new DatabendDialect(null);
        AtomicReference<String> sql = new AtomicReference<>();
        AtomicBoolean readOnly = new AtomicBoolean(false);

        Statement statement =
                (Statement)
                        Proxy.newProxyInstance(
                                getClass().getClassLoader(),
                                new Class<?>[] {Statement.class},
                                (proxy, method, args) -> {
                                    switch (method.getName()) {
                                        case "execute":
                                            sql.set((String) args[0]);
                                            return true;
                                        case "close":
                                            return null;
                                        case "isClosed":
                                            return false;
                                        default:
                                            return defaultValue(method.getReturnType());
                                    }
                                });

        Connection connection =
                (Connection)
                        Proxy.newProxyInstance(
                                getClass().getClassLoader(),
                                new Class<?>[] {Connection.class},
                                (proxy, method, args) -> {
                                    switch (method.getName()) {
                                        case "createStatement":
                                            return statement;
                                        case "setReadOnly":
                                            readOnly.set((Boolean) args[0]);
                                            return null;
                                        case "isReadOnly":
                                            return readOnly.get();
                                        default:
                                            return defaultValue(method.getReturnType());
                                    }
                                });

        dialect.initializeConnection(connection);

        assertEquals("SET geometry_output_format='EWKT'", sql.get());
        assertTrue(readOnly.get());
    }

    @Test
    void prepareGeometryValueUsesWktConstructorAndSrid() {
        StringBuffer sql = new StringBuffer();
        new DatabendDialect(null).prepareGeometryValue(Point.class, 2, 4326, Point.class, sql);
        assertEquals("ST_SETSRID(ST_GEOMETRYFROMWKT(?), 4326)", sql.toString());
    }

    @Test
    void setGeometryValueBindsWktText() throws Exception {
        AtomicReference<String> value = new AtomicReference<>();
        PreparedStatement ps =
                (PreparedStatement)
                        Proxy.newProxyInstance(
                                getClass().getClassLoader(),
                                new Class<?>[] {PreparedStatement.class},
                                (proxy, method, args) -> {
                                    switch (method.getName()) {
                                        case "setString":
                                            value.set((String) args[1]);
                                            return null;
                                        default:
                                            return defaultValue(method.getReturnType());
                                    }
                                });

        Point point = new GeometryFactory().createPoint(new Coordinate(120.1, 30.2));
        new DatabendDialect(null).setGeometryValue(point, 2, 4326, Point.class, ps, 1);

        assertEquals("POINT (120.1 30.2)", value.get());
    }

    private static Object defaultValue(Class<?> returnType) {
        if (returnType == Void.TYPE) {
            return null;
        }
        if (returnType == Boolean.TYPE) {
            return false;
        }
        if (returnType == Byte.TYPE) {
            return (byte) 0;
        }
        if (returnType == Short.TYPE) {
            return (short) 0;
        }
        if (returnType == Integer.TYPE) {
            return 0;
        }
        if (returnType == Long.TYPE) {
            return 0L;
        }
        if (returnType == Float.TYPE) {
            return 0f;
        }
        if (returnType == Double.TYPE) {
            return 0d;
        }
        if (returnType == Character.TYPE) {
            return '\0';
        }
        return null;
    }
}
