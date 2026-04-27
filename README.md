# gt-jdbc-databend

Standalone [GeoTools](https://geotools.org/) JDBC store module for [Databend](https://github.com/databendlabs/databend).

## Current scope

- Read-first JDBC datastore implementation for GeoServer
- Databend JDBC driver bootstrap and URL assembly
- Basic geometry decoding and prepared geometry binding
- Spatial filter SQL translation for common predicates
- Null primary key fallback because Databend JDBC metadata does not expose primary keys

## Build

```bash
mvn test
```

To make the GeoServer wrapper extension available to Maven, install this artifact locally first:

```bash
mvn install
```

To build the distributable jar:

```bash
mvn package
```

