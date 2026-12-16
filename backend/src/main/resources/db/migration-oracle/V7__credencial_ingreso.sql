ALTER TABLE usuario ADD (
    clave_hash VARCHAR2(500 CHAR),
    semilla_totp VARCHAR2(128 CHAR)
);
