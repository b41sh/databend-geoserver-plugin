package org.geotools.data.databend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.geotools.api.filter.FilterFactory;
import org.geotools.factory.CommonFactoryFinder;
import org.geotools.jdbc.JDBCDataStore;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.io.WKTReader;

class DatabendFilterToSQLTest {

    private final FilterFactory ff = CommonFactoryFinder.getFilterFactory();
    private final WKTReader wktReader = new WKTReader();

    @Test
    void encodesIntersectsWithPreparedGeometry() throws Exception {
        DatabendFilterToSQL sql = new DatabendFilterToSQL(new DatabendDialect(new JDBCDataStore()));

        String encoded =
                sql.encodeToString(ff.intersects(ff.property("geom"), ff.literal(wktReader.read("POINT (1 2)"))));

        assertEquals("WHERE ST_INTERSECTS(\"geom\", ST_GEOMETRYFROMWKT(?))", encoded);
        assertEquals(1, sql.getLiteralValues().size());
    }

    @Test
    void encodesBeyondAsNegatedDWithin() throws Exception {
        DatabendFilterToSQL sql = new DatabendFilterToSQL(new DatabendDialect(new JDBCDataStore()));

        String encoded = sql.encodeToString(
                ff.beyond(ff.property("geom"), ff.literal(wktReader.read("POINT (1 2)")), 10.0, "meters"));

        assertEquals("WHERE NOT (ST_DWITHIN(\"geom\", ST_GEOMETRYFROMWKT(?), 10.0))", encoded);
    }

    @Test
    void encodesDisjointAsNegatedIntersects() throws Exception {
        DatabendFilterToSQL sql = new DatabendFilterToSQL(new DatabendDialect(new JDBCDataStore()));

        String encoded =
                sql.encodeToString(ff.disjoint(ff.property("geom"), ff.literal(wktReader.read("POINT (1 2)"))));

        assertEquals("WHERE NOT (ST_INTERSECTS(\"geom\", ST_GEOMETRYFROMWKT(?)))", encoded);
    }

    @Test
    void advertisesSupportedSpatialFilters() throws Exception {
        DatabendFilterToSQL sql = new DatabendFilterToSQL(new DatabendDialect(new JDBCDataStore()));

        assertTrue(sql.getCapabilities()
                .supports(ff.intersects(ff.property("geom"), ff.literal(wktReader.read("POINT (1 2)")))));
        assertTrue(sql.getCapabilities()
                .supports(ff.disjoint(ff.property("geom"), ff.literal(wktReader.read("POINT (1 2)")))));
        assertTrue(sql.getCapabilities()
                .supports(ff.beyond(ff.property("geom"), ff.literal(wktReader.read("POINT (1 2)")), 10.0, "meters")));
    }
}
