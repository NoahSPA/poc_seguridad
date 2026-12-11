CREATE TABLE evento_auditoria (
    id VARCHAR2(36) PRIMARY KEY,
    ocurrido_en TIMESTAMP WITH TIME ZONE NOT NULL,
    solicitud_id VARCHAR2(36) NOT NULL,
    usuario VARCHAR2(64) NOT NULL,
    sesion_ref VARCHAR2(36) NOT NULL,
    accion VARCHAR2(40) NOT NULL,
    recurso VARCHAR2(32),
    resultado VARCHAR2(24) NOT NULL,
    decision_id VARCHAR2(36),
    politica VARCHAR2(32) NOT NULL,
    ip VARCHAR2(64) NOT NULL,
    agente VARCHAR2(160),
    dispositivo_ref VARCHAR2(64),
    delegacion_id VARCHAR2(36)
);

CREATE INDEX evento_auditoria_fecha ON evento_auditoria(ocurrido_en, id);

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