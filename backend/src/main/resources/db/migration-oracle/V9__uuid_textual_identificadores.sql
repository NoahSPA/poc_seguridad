-- Convierte únicamente identificadores RAW(16) a UUID textual canónico.
-- No convertir RAW(12), RAW(32), RAW(40) ni ningún campo de cifrado/hash/nonce.
-- La cuenta Flyway debe tener CREATE TABLE y EXECUTE sobre DBMS_METADATA durante
-- esta migración; ambos privilegios son temporales de operación y no del runtime.

CREATE TABLE UUID_MIG_COLS (TABLE_NAME VARCHAR2(128), COL_NAME VARCHAR2(128), OLD_NULLABLE CHAR(1), NEW_NAME VARCHAR2(128));
CREATE TABLE UUID_MIG_DDL (KIND VARCHAR2(10), NAME VARCHAR2(128), CTYPE CHAR(1), DDL_TEXT CLOB);

DECLARE
  v_count NUMBER;
  v_expected NUMBER;
  v_expected_pk NUMBER;
  v_expected_fk NUMBER;
BEGIN
  SELECT COUNT(*) INTO v_count FROM user_tab_columns
   WHERE data_type = 'RAW' AND data_length = 16;
  IF v_count = 0 THEN
    EXECUTE IMMEDIATE 'DROP TABLE UUID_MIG_DDL PURGE';
    EXECUTE IMMEDIATE 'DROP TABLE UUID_MIG_COLS PURGE';
    RETURN;
  END IF;

  SELECT COUNT(*) INTO v_expected_pk FROM user_constraints WHERE constraint_type = 'P';
  SELECT COUNT(*) INTO v_expected_fk FROM user_constraints WHERE constraint_type = 'R';

  FOR c IN (SELECT table_name, column_name, nullable FROM user_tab_columns
            WHERE data_type = 'RAW' AND data_length = 16
            ORDER BY table_name, column_id) LOOP
    INSERT INTO UUID_MIG_COLS VALUES (c.table_name, c.column_name, c.nullable,
      SUBSTR(c.column_name || '_TXT', 1, 30));
    EXECUTE IMMEDIATE 'ALTER TABLE ' || c.table_name || ' ADD (' ||
      SUBSTR(c.column_name || '_TXT', 1, 30) || ' VARCHAR2(36))';
    EXECUTE IMMEDIATE 'UPDATE ' || c.table_name || ' SET ' ||
      SUBSTR(c.column_name || '_TXT', 1, 30) ||
      ' = LOWER(SUBSTR(RAWTOHEX(' || c.column_name || '),1,8)||''-''||' ||
      'SUBSTR(RAWTOHEX(' || c.column_name || '),9,4)||''-''||' ||
      'SUBSTR(RAWTOHEX(' || c.column_name || '),13,4)||''-''||' ||
      'SUBSTR(RAWTOHEX(' || c.column_name || '),17,4)||''-''||' ||
      'SUBSTR(RAWTOHEX(' || c.column_name || '),21,12)) WHERE ' ||
      c.column_name || ' IS NOT NULL';
  END LOOP;
  COMMIT;

  FOR c IN (SELECT constraint_name, constraint_type FROM user_constraints
            WHERE constraint_type IN ('P','R','U','C')
              AND (constraint_type = 'R'
                   OR table_name IN (SELECT DISTINCT table_name FROM UUID_MIG_COLS))) LOOP
    IF c.constraint_type = 'R' THEN
      INSERT INTO UUID_MIG_DDL VALUES ('CONSTRAINT', c.constraint_name, c.constraint_type,
        DBMS_METADATA.GET_DDL('REF_CONSTRAINT', c.constraint_name, USER));
    ELSE
      INSERT INTO UUID_MIG_DDL VALUES ('CONSTRAINT', c.constraint_name, c.constraint_type,
        DBMS_METADATA.GET_DDL('CONSTRAINT', c.constraint_name, USER));
    END IF;
  END LOOP;
  FOR i IN (SELECT index_name FROM user_indexes
            WHERE table_name IN (SELECT DISTINCT table_name FROM UUID_MIG_COLS)
              AND index_name NOT IN (SELECT constraint_name FROM user_constraints
                                     WHERE constraint_type IN ('P','U'))
              AND NVL(index_type, 'NORMAL') NOT LIKE '%LOB%'
              AND generated = 'N') LOOP
    INSERT INTO UUID_MIG_DDL VALUES ('INDEX', i.index_name, NULL,
      DBMS_METADATA.GET_DDL('INDEX', i.index_name, USER));
  END LOOP;
  COMMIT;

  FOR x IN (SELECT constraint_name, table_name FROM user_constraints
            WHERE constraint_type IN ('P','R','U','C')
              AND table_name IN (SELECT DISTINCT table_name FROM UUID_MIG_COLS)) LOOP
    BEGIN
      EXECUTE IMMEDIATE 'ALTER TABLE ' || x.table_name ||
        ' DROP CONSTRAINT ' || x.constraint_name || ' CASCADE';
    EXCEPTION WHEN OTHERS THEN NULL;
    END;
  END LOOP;
  FOR i IN (SELECT index_name FROM user_indexes
            WHERE table_name IN (SELECT DISTINCT table_name FROM UUID_MIG_COLS)
              AND NVL(index_type, 'NORMAL') NOT LIKE '%LOB%'
              AND generated = 'N') LOOP
    BEGIN EXECUTE IMMEDIATE 'DROP INDEX ' || i.index_name;
    EXCEPTION WHEN OTHERS THEN NULL; END;
  END LOOP;

  FOR c IN (SELECT table_name, col_name, new_name, old_nullable FROM UUID_MIG_COLS
            ORDER BY table_name, col_name) LOOP
    EXECUTE IMMEDIATE 'ALTER TABLE ' || c.table_name || ' DROP COLUMN ' || c.col_name;
    EXECUTE IMMEDIATE 'ALTER TABLE ' || c.table_name || ' RENAME COLUMN ' ||
      c.new_name || ' TO ' || c.col_name;
    IF c.old_nullable = 'N' THEN
      BEGIN
        EXECUTE IMMEDIATE 'ALTER TABLE ' || c.table_name || ' MODIFY (' ||
          c.col_name || ' NOT NULL)';
      EXCEPTION WHEN OTHERS THEN
        IF SQLCODE != -1442 THEN RAISE; END IF;
      END;
    END IF;
  END LOOP;

  FOR d IN (SELECT ddl_text FROM UUID_MIG_DDL
            WHERE kind = 'CONSTRAINT' AND ctype IN ('P','U','C')
            ORDER BY CASE ctype WHEN 'P' THEN 1 WHEN 'U' THEN 2 ELSE 3 END, name) LOOP
    BEGIN
      EXECUTE IMMEDIATE d.ddl_text;
    EXCEPTION WHEN OTHERS THEN
      IF SQLCODE NOT IN (-1442, -2260) THEN
        RAISE_APPLICATION_ERROR(-20991, 'No se pudo recrear constraint base: ' || SQLERRM);
      END IF;
    END;
  END LOOP;
  FOR d IN (SELECT ddl_text FROM UUID_MIG_DDL
            WHERE kind = 'CONSTRAINT' AND ctype = 'R' ORDER BY name) LOOP
    BEGIN
      EXECUTE IMMEDIATE d.ddl_text;
    EXCEPTION WHEN OTHERS THEN
      IF SQLCODE != -2275 THEN
        RAISE_APPLICATION_ERROR(-20992, 'No se pudo recrear FK: ' || SQLERRM);
      END IF;
    END;
  END LOOP;
  FOR d IN (SELECT ddl_text FROM UUID_MIG_DDL WHERE kind = 'INDEX' ORDER BY name) LOOP
    BEGIN
      EXECUTE IMMEDIATE d.ddl_text;
    EXCEPTION WHEN OTHERS THEN
      RAISE_APPLICATION_ERROR(-20993, 'No se pudo recrear índice: ' || SQLERRM);
    END;
  END LOOP;

  SELECT COUNT(*) INTO v_count FROM user_constraints WHERE constraint_type = 'P';
  IF v_count != v_expected_pk THEN
    RAISE_APPLICATION_ERROR(-20994, 'Cantidad de PK no coincide');
  END IF;
  SELECT COUNT(*) INTO v_count FROM user_constraints WHERE constraint_type = 'R';
  IF v_count != v_expected_fk THEN
    RAISE_APPLICATION_ERROR(-20995, 'Cantidad de FK no coincide');
  END IF;

  EXECUTE IMMEDIATE 'DROP TABLE UUID_MIG_DDL PURGE';
  EXECUTE IMMEDIATE 'DROP TABLE UUID_MIG_COLS PURGE';
END;
/
