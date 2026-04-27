package org.geotools.data.databend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DatabendDataStoreFactoryTest {

    @Test
    void buildsBasicJdbcUrl() throws IOException {
        DatabendDataStoreFactory factory = new DatabendDataStoreFactory();
        Map<String, Object> params = new HashMap<>();
        params.put("dbtype", "databend");
        params.put("host", "localhost");
        params.put("port", 8000);
        params.put("database", "gis");

        assertEquals("jdbc:databend://localhost:8000/gis", factory.getJDBCUrl(params));
    }

    @Test
    void appendsSslAndSessionSettings() throws IOException {
        DatabendDataStoreFactory factory = new DatabendDataStoreFactory();
        Map<String, Object> params = new HashMap<>();
        params.put("dbtype", "databend");
        params.put("host", "cloud.example");
        params.put("port", 443);
        params.put("database", "gis");
        params.put("SSL", Boolean.TRUE);
        params.put("session_settings", "geometry_output_format=WKB");

        assertEquals(
                "jdbc:databend://cloud.example:443/gis?SSL=true&session_settings=geometry_output_format%3DWKB",
                factory.getJDBCUrl(params));
    }

    @Test
    void rejectsSchemaCreation() {
        DatabendDataStoreFactory factory = new DatabendDataStoreFactory();

        IOException error = assertThrows(IOException.class, () -> factory.createNewDataStore(new HashMap<>()));

        assertEquals("Databend store is read-only and does not support schema creation", error.getMessage());
    }
}
