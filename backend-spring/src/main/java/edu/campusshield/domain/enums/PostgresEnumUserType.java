package edu.campusshield.domain.enums;

import java.io.Serializable;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Objects;
import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.usertype.UserType;
import org.postgresql.util.PGobject;

public abstract class PostgresEnumUserType<E extends Enum<E> & PostgresEnum> implements UserType<E> {

    private final Class<E> enumClass;
    private final String pgTypeName;

    protected PostgresEnumUserType(Class<E> enumClass, String pgTypeName) {
        this.enumClass = enumClass;
        this.pgTypeName = pgTypeName;
    }

    @Override
    public int getSqlType() {
        return Types.OTHER;
    }

    @Override
    public Class<E> returnedClass() {
        return enumClass;
    }

    @Override
    public boolean equals(E x, E y) {
        return Objects.equals(x, y);
    }

    @Override
    public int hashCode(E x) {
        return Objects.hashCode(x);
    }

    @Override
    public E nullSafeGet(ResultSet rs, int position, SharedSessionContractImplementor session, Object owner)
            throws SQLException {
        String value = rs.getString(position);
        if (rs.wasNull() || value == null) {
            return null;
        }
        return PostgresEnum.fromValue(enumClass, value);
    }

    @Override
    public void nullSafeSet(PreparedStatement st, E value, int index, SharedSessionContractImplementor session)
            throws SQLException {
        if (value == null) {
            st.setNull(index, Types.OTHER, pgTypeName);
        } else {
            PGobject pgObject = new PGobject();
            pgObject.setType(pgTypeName);
            pgObject.setValue(value.pgValue());
            st.setObject(index, pgObject);
        }
    }

    @Override
    public E deepCopy(E value) {
        return value;
    }

    @Override
    public boolean isMutable() {
        return false;
    }

    @Override
    public Serializable disassemble(E value) {
        return value;
    }

    @Override
    @SuppressWarnings("unchecked")
    public E assemble(Serializable cached, Object owner) {
        return (E) cached;
    }
}
