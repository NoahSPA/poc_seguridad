WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
SELECT table_name, column_name, data_type FROM all_tab_columns
WHERE owner='CRYPTO_OWNER' AND table_name IN ('CRYPTO_CASO','CRYPTO_DOCUMENTO')
ORDER BY table_name,column_id;
SELECT version_kek,COUNT(*) FROM crypto_owner.crypto_documento GROUP BY version_kek;
SELECT COUNT(*) AS filas_invalidas FROM crypto_owner.crypto_documento
WHERE LENGTH(RAWTOHEX(nonce))<>24 OR DBMS_LOB.GETLENGTH(contenido) NOT BETWEEN 17 AND 10485776;
