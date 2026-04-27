package org.geotools.data.databend;

import java.sql.Connection;
import java.sql.SQLException;
import org.geotools.jdbc.JDBCDataStore;
import org.geotools.jdbc.NullPrimaryKey;
import org.geotools.jdbc.PrimaryKey;
import org.geotools.jdbc.PrimaryKeyFinder;

/**
 * Databend metadata does not currently expose primary keys through JDBC metadata, so the store is treated as read-only
 * and uses a null primary key by default.
 */
public class DatabendPrimaryKeyFinder extends PrimaryKeyFinder {

    @Override
    public PrimaryKey getPrimaryKey(JDBCDataStore store, String schema, String table, Connection cx)
            throws SQLException {
        return new NullPrimaryKey(table);
    }
}
