-- Inventario de solo lectura. Ejecutar como el esquema de aplicación, sin DDL.
-- No imprime claves ni contenidos de tablas.

SET PAGESIZE 0 FEEDBACK OFF HEADING OFF VERIFY OFF
SELECT 'USER_TABLES=' || COUNT(*) FROM user_tables;
SELECT 'USER_TAB_COLUMNS=' || COUNT(*) FROM user_tab_columns;
SELECT 'USER_CONSTRAINTS=' || COUNT(*) FROM user_constraints;
SELECT 'USER_CONS_COLUMNS=' || COUNT(*) FROM user_cons_columns;
SELECT 'USER_INDEXES=' || COUNT(*) FROM user_indexes;
SELECT 'USER_IND_COLUMNS=' || COUNT(*) FROM user_ind_columns;
SELECT 'USER_SEQUENCES=' || COUNT(*) FROM user_sequences;
SELECT 'USER_TRIGGERS=' || COUNT(*) FROM user_triggers;
SELECT 'USER_TAB_COMMENTS=' || COUNT(*) FROM user_tab_comments;
SELECT 'USER_COL_COMMENTS=' || COUNT(*) FROM user_col_comments;
SELECT table_name FROM user_tables ORDER BY table_name;
