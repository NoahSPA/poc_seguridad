CREATE TABLE documento_reservado (
    rit VARCHAR(16) NOT NULL REFERENCES causa_restringida(rit),
    version_contenido INTEGER NOT NULL CHECK (version_contenido > 0),
    version_aad SMALLINT NOT NULL CHECK (version_aad > 0),
    version_kek VARCHAR(10) NOT NULL,
    nonce BINARY(12) NOT NULL,
    dek_envuelta BINARY(40) NOT NULL,
    ciphertext VARBINARY(1048592) NOT NULL CHECK (OCTET_LENGTH(ciphertext) >= 16),
    PRIMARY KEY (rit, version_contenido)
);
