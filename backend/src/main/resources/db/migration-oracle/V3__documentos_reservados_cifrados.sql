CREATE TABLE documento_reservado (
    rit VARCHAR2(16) NOT NULL,
    version_contenido NUMBER(10) NOT NULL,
    version_aad NUMBER(5) NOT NULL,
    version_kek VARCHAR2(10) NOT NULL,
    nonce RAW(12) NOT NULL,
    dek_envuelta RAW(40) NOT NULL,
    ciphertext BLOB NOT NULL,
    CONSTRAINT documento_reservado_pk PRIMARY KEY (rit, version_contenido),
    CONSTRAINT documento_reservado_rit_fk FOREIGN KEY (rit) REFERENCES causa_restringida(rit),
    CONSTRAINT documento_reservado_version_ck CHECK (version_contenido > 0),
    CONSTRAINT documento_reservado_aad_ck CHECK (version_aad > 0)
);