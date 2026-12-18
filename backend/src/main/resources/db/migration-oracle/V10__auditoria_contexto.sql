DECLARE
    PROCEDURE add_column_if_missing(p_name VARCHAR2, p_definition VARCHAR2) IS
        v_count NUMBER;
    BEGIN
        SELECT COUNT(*) INTO v_count
        FROM user_tab_columns
        WHERE table_name = 'AUDITORIA_SEGURIDAD' AND column_name = UPPER(p_name);
        IF v_count = 0 THEN
            EXECUTE IMMEDIATE 'ALTER TABLE auditoria_seguridad ADD (' || p_name || ' ' || p_definition || ')';
        END IF;
    END;
BEGIN
    add_column_if_missing('IP_ORIGEN', 'VARCHAR2(45 CHAR)');
    add_column_if_missing('AGENTE', 'VARCHAR2(256 CHAR)');
    add_column_if_missing('DISPOSITIVO_REF', 'VARCHAR2(128 CHAR)');
END;
/
