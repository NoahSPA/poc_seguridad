WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
-- Ejecutar con CURRENT_SCHEMA=CRYPTO_OWNER en la PDB aislada.
BEGIN
  IF SYS_CONTEXT('USERENV','CURRENT_SCHEMA') <> 'CRYPTO_OWNER'
     OR SYS_CONTEXT('USERENV','CON_NAME') <> 'CRYPTOPDB' THEN
    RAISE_APPLICATION_ERROR(-20001,'Se requiere CRYPTOPDB y CRYPTO_OWNER');
  END IF;
END;
/
CREATE TABLE crypto_caso (
  rit VARCHAR2(16 CHAR) PRIMARY KEY,
  doc_id VARCHAR2(36 CHAR) NOT NULL UNIQUE,
  escritor VARCHAR2(64 CHAR) NOT NULL
);
CREATE TABLE crypto_documento (
  doc_id VARCHAR2(36 CHAR) NOT NULL REFERENCES crypto_caso(doc_id),
  version_contenido NUMBER(10) NOT NULL CHECK (version_contenido BETWEEN 1 AND 2147483647),
  formato NUMBER(2) NOT NULL CHECK (formato = 1),
  algoritmo VARCHAR2(20 CHAR) DEFAULT 'AES-256-GCM' NOT NULL CHECK (algoritmo = 'AES-256-GCM'),
  dominio VARCHAR2(30 CHAR) DEFAULT 'reservados' NOT NULL CHECK (dominio = 'reservados'),
  alias_kek VARCHAR2(50 CHAR) NOT NULL CHECK (alias_kek = 'unijud-reservados'),
  version_kek NUMBER(10) NOT NULL CHECK (version_kek > 0),
  dek_envuelta VARCHAR2(4000 BYTE) NOT NULL,
  nonce RAW(12) NOT NULL,
  contenido BLOB NOT NULL,
  revision NUMBER(12) DEFAULT 0 NOT NULL CHECK (revision >= 0),
  solicitud VARCHAR2(36 CHAR) NOT NULL,
  decision_id VARCHAR2(36 CHAR) NOT NULL,
  creado_en TIMESTAMP WITH TIME ZONE DEFAULT SYSTIMESTAMP NOT NULL,
  PRIMARY KEY(doc_id, version_contenido), UNIQUE(doc_id, solicitud)
);
CREATE INDEX ix_crypto_kek ON crypto_documento(alias_kek,version_kek);
