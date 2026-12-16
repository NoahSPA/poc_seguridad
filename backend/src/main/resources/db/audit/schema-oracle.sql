CREATE TABLE auditoria_seguridad (
    id_evento RAW(16) PRIMARY KEY,
    correlacion RAW(16) NOT NULL,
    decision_id RAW(16),
    actor RAW(16),
    id_recurso RAW(16),
    accion VARCHAR2(100 CHAR) NOT NULL,
    resultado VARCHAR2(30 CHAR) NOT NULL,
    motivo VARCHAR2(100 CHAR),
    ocurrido_en TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    hash_anterior RAW(32),
    hash_propio RAW(32) NOT NULL,
    CONSTRAINT ck_aud_resultado CHECK (resultado IN ('PERMIT', 'DENY', 'NOT_APPLICABLE', 'INDETERMINATE', 'ERROR'))
);

CREATE INDEX ix_aud_actor_fecha ON auditoria_seguridad (actor, ocurrido_en);

CREATE TABLE delegacion_causa (
    id VARCHAR2(36) PRIMARY KEY,
    otorgante VARCHAR2(64) NOT NULL,
    beneficiario VARCHAR2(64) NOT NULL,
    rit VARCHAR2(16) NOT NULL,
    accion VARCHAR2(32) NOT NULL CHECK (accion = 'LECTURA_RESERVADA'),
    inicio TIMESTAMP(9) WITH TIME ZONE NOT NULL,
    expira TIMESTAMP(9) WITH TIME ZONE NOT NULL,
    motivo VARCHAR2(200) NOT NULL,
    ticket VARCHAR2(64),
    excepcional NUMBER(1) DEFAULT 0 NOT NULL CHECK (excepcional IN (0, 1)),
    CONSTRAINT delegacion_causa_distinta CHECK (otorgante <> beneficiario),
    CONSTRAINT delegacion_causa_vigencia CHECK (inicio < expira)
);

CREATE INDEX delegacion_vigente ON delegacion_causa(beneficiario, rit, accion, expira);

CREATE TABLE revocacion_delegacion (
    delegacion_id VARCHAR2(36) PRIMARY KEY REFERENCES delegacion_causa(id),
    momento TIMESTAMP(9) WITH TIME ZONE NOT NULL,
    responsable VARCHAR2(64) NOT NULL
);