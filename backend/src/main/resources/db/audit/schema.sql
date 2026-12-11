CREATE TABLE IF NOT EXISTS evento_auditoria (
    id UUID PRIMARY KEY,
    ocurrido_en TIMESTAMP WITH TIME ZONE NOT NULL,
    solicitud_id UUID NOT NULL,
    usuario VARCHAR(64) NOT NULL,
    sesion_ref UUID NOT NULL,
    accion VARCHAR(40) NOT NULL,
    recurso VARCHAR(32),
    resultado VARCHAR(24) NOT NULL,
    decision_id UUID,
    politica VARCHAR(32) NOT NULL,
    ip VARCHAR(64) NOT NULL,
    agente VARCHAR(160),
    dispositivo_ref VARCHAR(64)
);

CREATE INDEX IF NOT EXISTS evento_auditoria_fecha ON evento_auditoria(ocurrido_en, id);

ALTER TABLE evento_auditoria ADD COLUMN IF NOT EXISTS delegacion_id UUID;

CREATE TABLE IF NOT EXISTS delegacion_causa (
    id UUID PRIMARY KEY,
    otorgante VARCHAR(64) NOT NULL,
    beneficiario VARCHAR(64) NOT NULL,
    rit VARCHAR(16) NOT NULL,
    accion VARCHAR(32) NOT NULL CHECK (accion = 'LECTURA_RESERVADA'),
    inicio TIMESTAMP(9) WITH TIME ZONE NOT NULL,
    expira TIMESTAMP(9) WITH TIME ZONE NOT NULL,
    motivo VARCHAR(200) NOT NULL,
    ticket VARCHAR(64),
    CHECK (otorgante <> beneficiario AND inicio < expira)
);

CREATE INDEX IF NOT EXISTS delegacion_vigente ON delegacion_causa(beneficiario, rit, accion, expira);
ALTER TABLE delegacion_causa ADD COLUMN IF NOT EXISTS excepcional BOOLEAN DEFAULT FALSE NOT NULL;

CREATE TABLE IF NOT EXISTS revocacion_delegacion (
    delegacion_id UUID PRIMARY KEY REFERENCES delegacion_causa(id),
    momento TIMESTAMP(9) WITH TIME ZONE NOT NULL,
    responsable VARCHAR(64) NOT NULL
);
