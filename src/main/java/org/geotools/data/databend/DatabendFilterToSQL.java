package org.geotools.data.databend;

import java.io.IOException;
import org.geotools.api.filter.expression.Expression;
import org.geotools.api.filter.expression.Literal;
import org.geotools.api.filter.expression.PropertyName;
import org.geotools.api.filter.spatial.BBOX;
import org.geotools.api.filter.spatial.Beyond;
import org.geotools.api.filter.spatial.BinarySpatialOperator;
import org.geotools.api.filter.spatial.Contains;
import org.geotools.api.filter.spatial.Disjoint;
import org.geotools.api.filter.spatial.DWithin;
import org.geotools.api.filter.spatial.DistanceBufferOperator;
import org.geotools.api.filter.spatial.Equals;
import org.geotools.api.filter.spatial.Intersects;
import org.geotools.api.filter.spatial.Within;
import org.geotools.data.jdbc.FilterToSQL;
import org.geotools.filter.FilterCapabilities;
import org.geotools.jdbc.PreparedFilterToSQL;
import org.geotools.jdbc.SQLDialect;

public class DatabendFilterToSQL extends PreparedFilterToSQL {

    public DatabendFilterToSQL(DatabendDialect dialect) {
        super(dialect);
        setSqlNameEscape(dialect.getNameEscape());
    }

    @Override
    protected FilterCapabilities createFilterCapabilities() {
        FilterCapabilities capabilities = new FilterCapabilities();
        capabilities.addAll(SQLDialect.BASE_DBMS_CAPABILITIES);
        capabilities.addType(BBOX.class);
        capabilities.addType(Intersects.class);
        capabilities.addType(Contains.class);
        capabilities.addType(Within.class);
        capabilities.addType(Equals.class);
        capabilities.addType(DWithin.class);
        capabilities.addType(Beyond.class);
        capabilities.addType(Disjoint.class);
        return capabilities;
    }

    @Override
    protected Object visitBinarySpatialOperator(
            BinarySpatialOperator filter, PropertyName property, Literal geometry, boolean swapped, Object extraData) {
        SpatialFunction function = getFunction(filter, swapped);
        encodeSpatialFunction(filter, property, geometry, currentGeometry != null ? currentGeometry : extraData, function);
        return extraData;
    }

    @Override
    protected Object visitBinarySpatialOperator(
            BinarySpatialOperator filter, Expression e1, Expression e2, Object extraData) {
        SpatialFunction function = getFunction(filter, false);
        encodeSpatialFunction(filter, e1, e2, extraData, function);
        return extraData;
    }

    private void encodeSpatialFunction(
            BinarySpatialOperator filter, Expression e1, Expression e2, Object extraData, SpatialFunction function) {
        try {
            if (function.negated()) {
                out.write("NOT (");
            }
            out.write(function.name());
            out.write("(");
            e1.accept(this, extraData);
            out.write(", ");
            e2.accept(this, extraData);
            if (filter instanceof DistanceBufferOperator distanceFilter) {
                out.write(", ");
                out.write(Double.toString(getDistanceInNativeUnits(distanceFilter)));
            }
            out.write(")");
            if (function.negated()) {
                out.write(")");
            }
        } catch (IOException e) {
            throw new RuntimeException(IO_ERROR, e);
        }
    }

    private SpatialFunction getFunction(BinarySpatialOperator filter, boolean swapped) {
        if (filter instanceof BBOX || filter instanceof Intersects) {
            return new SpatialFunction("ST_INTERSECTS", false);
        }
        if (filter instanceof Contains) {
            return new SpatialFunction(swapped ? "ST_WITHIN" : "ST_CONTAINS", false);
        }
        if (filter instanceof Within) {
            return new SpatialFunction(swapped ? "ST_CONTAINS" : "ST_WITHIN", false);
        }
        if (filter instanceof Equals) {
            return new SpatialFunction("ST_EQUALS", false);
        }
        if (filter instanceof DWithin) {
            return new SpatialFunction("ST_DWITHIN", false);
        }
        if (filter instanceof Beyond) {
            return new SpatialFunction("ST_DWITHIN", true);
        }
        if (filter instanceof Disjoint) {
            return new SpatialFunction("ST_INTERSECTS", true);
        }
        throw new UnsupportedOperationException(
                "Unsupported spatial filter: " + filter.getClass().getName());
    }

    private record SpatialFunction(String name, boolean negated) {}
}
