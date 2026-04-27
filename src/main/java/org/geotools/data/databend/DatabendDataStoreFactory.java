package org.geotools.data.databend;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import org.geotools.api.data.Parameter;
import org.geotools.jdbc.JDBCDataStore;
import org.geotools.jdbc.JDBCDataStoreFactory;
import org.geotools.jdbc.SQLDialect;

public class DatabendDataStoreFactory extends JDBCDataStoreFactory {

    public static final Param DBTYPE = new Param(
            "dbtype", String.class, "Type", true, "databend", Collections.singletonMap(Parameter.LEVEL, "program"));

    public static final Param PORT = new Param("port", Integer.class, "Port", true, 8000);

    public static final Param SCHEMA = new Param("schema", String.class, "Schema", false, "default");

    public static final Param SSL = new Param("SSL", Boolean.class, "Enable TLS", false, Boolean.FALSE);

    public static final Param JDBC_URL = new Param("jdbc url", String.class, "Full Databend JDBC URL", false);

    public static final Param SESSION_SETTINGS =
            new Param("session_settings", String.class, "Databend session settings", false);

    @Override
    protected SQLDialect createSQLDialect(JDBCDataStore dataStore) {
        return new DatabendDialect(dataStore);
    }

    @Override
    protected SQLDialect createSQLDialect(JDBCDataStore dataStore, Map<String, ?> params) {
        return createSQLDialect(dataStore);
    }

    @Override
    protected JDBCDataStore createDataStoreInternal(JDBCDataStore dataStore, Map<String, ?> params) throws IOException {
        dataStore.setPrimaryKeyFinder(new DatabendPrimaryKeyFinder());
        dataStore.setExposePrimaryKeyColumns(false);
        return dataStore;
    }

    @Override
    public org.geotools.api.data.DataStore createNewDataStore(Map<String, ?> params) throws IOException {
        throw new IOException("Databend store is read-only and does not support schema creation");
    }

    @Override
    protected String getDatabaseID() {
        return (String) DBTYPE.sample;
    }

    @Override
    public String getDisplayName() {
        return "Databend";
    }

    @Override
    public String getDescription() {
        return "Databend analytical database";
    }

    @Override
    protected String getDriverClassName() {
        return "com.databend.jdbc.DatabendDriver";
    }

    @Override
    protected void setupParameters(Map<String, Object> parameters) {
        super.setupParameters(parameters);
        parameters.put(DBTYPE.key, DBTYPE);
        parameters.put(PORT.key, PORT);
        parameters.put(SCHEMA.key, SCHEMA);
        parameters.put(SSL.key, SSL);
        parameters.put(JDBC_URL.key, JDBC_URL);
        parameters.put(SESSION_SETTINGS.key, SESSION_SETTINGS);
    }

    @Override
    protected String getValidationQuery() {
        return "SELECT 1";
    }

    @Override
    protected String getJDBCUrl(Map<String, ?> params) throws IOException {
        String explicit = (String) JDBC_URL.lookUp(params);
        if (explicit != null && !explicit.isBlank()) {
            return explicit;
        }

        String host = (String) HOST.lookUp(params);
        Integer port = (Integer) PORT.lookUp(params);
        String database = (String) DATABASE.lookUp(params);
        Boolean ssl = (Boolean) SSL.lookUp(params);
        String sessionSettings = (String) SESSION_SETTINGS.lookUp(params);

        StringBuilder url = new StringBuilder("jdbc:databend://");
        url.append(host);
        if (port != null) {
            url.append(":").append(port);
        }
        if (database != null && !database.isBlank()) {
            url.append("/").append(database);
        }

        boolean hasQuery = false;
        if (Boolean.TRUE.equals(ssl)) {
            url.append(hasQuery ? "&" : "?").append("SSL=true");
            hasQuery = true;
        }
        if (sessionSettings != null && !sessionSettings.isBlank()) {
            url.append(hasQuery ? "&" : "?")
                    .append("session_settings=")
                    .append(URLEncoder.encode(sessionSettings, StandardCharsets.UTF_8));
        }

        return url.toString();
    }
}
