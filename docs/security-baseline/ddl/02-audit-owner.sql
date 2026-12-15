-- Bitacora del modelo 1.0. CURRENT_SCHEMA = AUDIT_OWNER.
-- Sin DROP. Sin claves foraneas hacia UNIJUD_APP.
-- Ejecutar despues de 01 y solo si AUDIT_WRITER y AUDIT_READER ya existen.

CREATE TABLE auditoria_seguridad (
    id_evento RAW(16) PRIMARY KEY,
    correlacion RAW(16) NOT NULL,
    decision_id RAW(16),
    actor RAW(16),
    id_recurso RAW(16),
    version_recurso NUMBER(19,0),
    accion VARCHAR2(100 CHAR) NOT NULL,
    resultado VARCHAR2(30 CHAR) NOT NULL,
    motivo VARCHAR2(100 CHAR),
    generacion NUMBER(19,0),
    num_revision NUMBER(19,0),
    id_politica_version RAW(16),
    ocurrido_en TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    estado_criptografico VARCHAR2(30 CHAR),
    hash_anterior RAW(32),
    hash_propio RAW(32) NOT NULL,
    id_lote RAW(16),
    CONSTRAINT ck_aud_resultado CHECK (resultado IN ('PERMIT', 'DENY', 'NOT_APPLICABLE', 'INDETERMINATE', 'ERROR'))
);

CREATE INDEX ix_aud_actor_fecha ON auditoria_seguridad (actor, ocurrido_en);
CREATE INDEX ix_aud_recurso_fecha ON auditoria_seguridad (id_recurso, ocurrido_en);

CREATE TABLE auditoria_decision_regla (
    id_decision_regla RAW(16) PRIMARY KEY,
    id_evento RAW(16) NOT NULL,
    id_regla RAW(16) NOT NULL,
    efecto VARCHAR2(10 CHAR) NOT NULL,
    aplicable NUMBER(1,0) NOT NULL,
    CONSTRAINT fk_adr_evento FOREIGN KEY (id_evento) REFERENCES auditoria_seguridad (id_evento),
    CONSTRAINT ck_adr_efecto CHECK (efecto IN ('ALLOW', 'DENY')),
    CONSTRAINT ck_adr_aplicable CHECK (aplicable IN (0, 1))
);

CREATE OR REPLACE TRIGGER trg_aud_append_only
    BEFORE UPDATE OR DELETE ON auditoria_seguridad
    FOR EACH ROW
BEGIN
    RAISE_APPLICATION_ERROR(-20003, 'La auditoria no se modifica ni se borra');
END;
/

CREATE OR REPLACE TRIGGER trg_adr_append_only
    BEFORE UPDATE OR DELETE ON auditoria_decision_regla
    FOR EACH ROW
BEGIN
    RAISE_APPLICATION_ERROR(-20004, 'El fundamento de la decision no se modifica');
END;
/

GRANT INSERT ON auditoria_seguridad TO audit_writer;
GRANT INSERT ON auditoria_decision_regla TO audit_writer;
GRANT SELECT ON auditoria_seguridad TO audit_reader;
GRANT SELECT ON auditoria_decision_regla TO audit_reader;
