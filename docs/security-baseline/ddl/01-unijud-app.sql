-- Modelo 1.0 para UNIJUD_APP. Fuera de Flyway. Sin DROP ni TRUNCATE.
-- No ejecutar sin respaldo verificable. CURRENT_SCHEMA = UNIJUD_APP.

CREATE TABLE usuario (
    id_usuario RAW(16) PRIMARY KEY,
    proveedor VARCHAR2(100 CHAR) NOT NULL,
    subject VARCHAR2(200 CHAR) NOT NULL,
    estado VARCHAR2(20 CHAR) NOT NULL,
    creado_en TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    cerrado_en TIMESTAMP(6) WITH TIME ZONE,
    clave_hash VARCHAR2(500 CHAR),
    semilla_totp VARCHAR2(128 CHAR),
    CONSTRAINT uk_usuario_identidad UNIQUE (proveedor, subject),
    CONSTRAINT ck_usuario_estado CHECK (estado IN ('ACTIVO', 'SUSPENDIDO', 'CERRADO', 'SISTEMA')),
    CONSTRAINT ck_usuario_cierre CHECK (cerrado_en IS NULL OR cerrado_en >= creado_en)
);

CREATE TABLE rol (
    id_rol RAW(16) PRIMARY KEY,
    codigo VARCHAR2(100 CHAR) NOT NULL,
    nombre VARCHAR2(200 CHAR) NOT NULL,
    descripcion VARCHAR2(400 CHAR) NOT NULL,
    estado VARCHAR2(20 CHAR) NOT NULL,
    CONSTRAINT uk_rol_codigo UNIQUE (codigo),
    CONSTRAINT ck_rol_estado CHECK (estado IN ('ACTIVO', 'RETIRADO'))
);

CREATE TABLE permiso (
    id_permiso RAW(16) PRIMARY KEY,
    codigo VARCHAR2(100 CHAR) NOT NULL,
    dominio VARCHAR2(100 CHAR) NOT NULL,
    operacion VARCHAR2(200 CHAR) NOT NULL,
    estado VARCHAR2(20 CHAR) NOT NULL,
    CONSTRAINT uk_permiso_codigo UNIQUE (codigo),
    CONSTRAINT ck_permiso_estado CHECK (estado IN ('ACTIVO', 'RETIRADO'))
);

CREATE TABLE competencia (
    id_competencia RAW(16) PRIMARY KEY,
    codigo VARCHAR2(100 CHAR) NOT NULL,
    descripcion VARCHAR2(400 CHAR) NOT NULL,
    estado VARCHAR2(20 CHAR) NOT NULL,
    CONSTRAINT uk_competencia_codigo UNIQUE (codigo),
    CONSTRAINT ck_competencia_estado CHECK (estado IN ('ACTIVO', 'RETIRADO'))
);

CREATE TABLE tribunal (
    id_tribunal RAW(16) PRIMARY KEY,
    codigo VARCHAR2(100 CHAR) NOT NULL,
    descripcion VARCHAR2(400 CHAR) NOT NULL,
    estado VARCHAR2(20 CHAR) NOT NULL,
    CONSTRAINT uk_tribunal_codigo UNIQUE (codigo),
    CONSTRAINT ck_tribunal_estado CHECK (estado IN ('ACTIVO', 'RETIRADO'))
);

CREATE TABLE tribunal_competencia (
    id_tribunal_competencia RAW(16) PRIMARY KEY,
    id_tribunal RAW(16) NOT NULL,
    id_competencia RAW(16) NOT NULL,
    inicio TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    fin TIMESTAMP(6) WITH TIME ZONE,
    asignador RAW(16) NOT NULL,
    CONSTRAINT fk_tc_tribunal FOREIGN KEY (id_tribunal) REFERENCES tribunal (id_tribunal),
    CONSTRAINT fk_tc_competencia FOREIGN KEY (id_competencia) REFERENCES competencia (id_competencia),
    CONSTRAINT fk_tc_asignador FOREIGN KEY (asignador) REFERENCES usuario (id_usuario),
    CONSTRAINT ck_tc_vigencia CHECK (fin IS NULL OR fin > inicio)
);

CREATE UNIQUE INDEX ux_tc_abierta ON tribunal_competencia (
    CASE WHEN fin IS NULL THEN id_tribunal END,
    CASE WHEN fin IS NULL THEN id_competencia END
);

CREATE TABLE ambito (
    id_ambito RAW(16) PRIMARY KEY,
    tipo VARCHAR2(20 CHAR) NOT NULL,
    id_competencia RAW(16),
    id_tribunal RAW(16),
    inicio TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    fin TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT fk_ambito_competencia FOREIGN KEY (id_competencia) REFERENCES competencia (id_competencia),
    CONSTRAINT fk_ambito_tribunal FOREIGN KEY (id_tribunal) REFERENCES tribunal (id_tribunal),
    CONSTRAINT ck_ambito_tipo CHECK (
        (tipo = 'GLOBAL' AND id_competencia IS NULL AND id_tribunal IS NULL)
        OR (tipo = 'COMPETENCIA' AND id_competencia IS NOT NULL AND id_tribunal IS NULL)
        OR (tipo = 'TRIBUNAL' AND id_tribunal IS NOT NULL)
    ),
    CONSTRAINT ck_ambito_vigencia CHECK (fin IS NULL OR fin > inicio)
);

CREATE TABLE usuario_rol (
    id_usuario_rol RAW(16) PRIMARY KEY,
    id_usuario RAW(16) NOT NULL,
    id_rol RAW(16) NOT NULL,
    id_ambito RAW(16) NOT NULL,
    inicio TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    fin TIMESTAMP(6) WITH TIME ZONE,
    revocado_en TIMESTAMP(6) WITH TIME ZONE,
    asignador RAW(16) NOT NULL,
    CONSTRAINT fk_ur_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario),
    CONSTRAINT fk_ur_rol FOREIGN KEY (id_rol) REFERENCES rol (id_rol),
    CONSTRAINT fk_ur_ambito FOREIGN KEY (id_ambito) REFERENCES ambito (id_ambito),
    CONSTRAINT fk_ur_asignador FOREIGN KEY (asignador) REFERENCES usuario (id_usuario),
    CONSTRAINT ck_ur_vigencia CHECK (fin IS NULL OR fin > inicio)
);

CREATE UNIQUE INDEX ux_usuario_rol_abierto ON usuario_rol (
    CASE WHEN fin IS NULL AND revocado_en IS NULL THEN id_usuario END,
    CASE WHEN fin IS NULL AND revocado_en IS NULL THEN id_rol END,
    CASE WHEN fin IS NULL AND revocado_en IS NULL THEN id_ambito END
);

CREATE INDEX ix_usuario_rol_busqueda ON usuario_rol (id_usuario, id_rol, id_ambito);

CREATE TABLE rol_permiso (
    id_rol_permiso RAW(16) PRIMARY KEY,
    id_rol RAW(16) NOT NULL,
    id_permiso RAW(16) NOT NULL,
    inicio TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    fin TIMESTAMP(6) WITH TIME ZONE,
    asignador RAW(16) NOT NULL,
    CONSTRAINT fk_rp_rol FOREIGN KEY (id_rol) REFERENCES rol (id_rol),
    CONSTRAINT fk_rp_permiso FOREIGN KEY (id_permiso) REFERENCES permiso (id_permiso),
    CONSTRAINT fk_rp_asignador FOREIGN KEY (asignador) REFERENCES usuario (id_usuario),
    CONSTRAINT ck_rp_vigencia CHECK (fin IS NULL OR fin > inicio)
);

CREATE UNIQUE INDEX ux_rol_permiso_abierto ON rol_permiso (
    CASE WHEN fin IS NULL THEN id_rol END,
    CASE WHEN fin IS NULL THEN id_permiso END
);

CREATE INDEX ix_rol_permiso_busqueda ON rol_permiso (id_rol, id_permiso);

CREATE TABLE usuario_tribunal (
    id_usuario_tribunal RAW(16) PRIMARY KEY,
    id_usuario RAW(16) NOT NULL,
    id_tribunal RAW(16) NOT NULL,
    inicio TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    fin TIMESTAMP(6) WITH TIME ZONE,
    asignador RAW(16) NOT NULL,
    CONSTRAINT fk_ut_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario),
    CONSTRAINT fk_ut_tribunal FOREIGN KEY (id_tribunal) REFERENCES tribunal (id_tribunal),
    CONSTRAINT fk_ut_asignador FOREIGN KEY (asignador) REFERENCES usuario (id_usuario),
    CONSTRAINT ck_ut_vigencia CHECK (fin IS NULL OR fin > inicio)
);

CREATE UNIQUE INDEX ux_usuario_tribunal_abierto ON usuario_tribunal (
    CASE WHEN fin IS NULL THEN id_usuario END,
    CASE WHEN fin IS NULL THEN id_tribunal END
);

CREATE INDEX ix_usuario_tribunal_busqueda ON usuario_tribunal (id_usuario, id_tribunal);

CREATE TABLE grupo (
    id_grupo RAW(16) PRIMARY KEY,
    codigo VARCHAR2(100 CHAR) NOT NULL,
    nombre VARCHAR2(200 CHAR) NOT NULL,
    id_ambito RAW(16) NOT NULL,
    estado VARCHAR2(20 CHAR) NOT NULL,
    CONSTRAINT uk_grupo_codigo UNIQUE (codigo),
    CONSTRAINT fk_grupo_ambito FOREIGN KEY (id_ambito) REFERENCES ambito (id_ambito),
    CONSTRAINT ck_grupo_estado CHECK (estado IN ('ACTIVO', 'RETIRADO'))
);

CREATE TABLE grupo_usuario (
    id_grupo_usuario RAW(16) PRIMARY KEY,
    id_grupo RAW(16) NOT NULL,
    id_usuario RAW(16) NOT NULL,
    inicio TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    fin TIMESTAMP(6) WITH TIME ZONE,
    asignador RAW(16) NOT NULL,
    CONSTRAINT fk_gu_grupo FOREIGN KEY (id_grupo) REFERENCES grupo (id_grupo),
    CONSTRAINT fk_gu_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario),
    CONSTRAINT fk_gu_asignador FOREIGN KEY (asignador) REFERENCES usuario (id_usuario),
    CONSTRAINT ck_gu_vigencia CHECK (fin IS NULL OR fin > inicio)
);

CREATE UNIQUE INDEX ux_grupo_usuario_abierto ON grupo_usuario (
    CASE WHEN fin IS NULL THEN id_grupo END,
    CASE WHEN fin IS NULL THEN id_usuario END
);

CREATE INDEX ix_grupo_usuario_busqueda ON grupo_usuario (id_usuario, id_grupo);

CREATE TABLE clave_referencia (
    id_clave RAW(16) PRIMARY KEY,
    codigo VARCHAR2(100 CHAR) NOT NULL,
    proposito VARCHAR2(100 CHAR) NOT NULL,
    proveedor VARCHAR2(100 CHAR) NOT NULL,
    mount VARCHAR2(100 CHAR) NOT NULL,
    identidad_clave VARCHAR2(200 CHAR) NOT NULL,
    ambiente VARCHAR2(100 CHAR) NOT NULL,
    estado VARCHAR2(30 CHAR) NOT NULL,
    CONSTRAINT uk_clave_codigo UNIQUE (codigo),
    CONSTRAINT ck_clave_estado CHECK (estado IN (
        'PENDIENTE_ACL', 'ACTIVA', 'EN_ROTACION', 'HISTORICA', 'SUSPENDIDA', 'COMPROMETIDA'
    ))
);

CREATE TABLE tipo_causa (
    id_tipo_causa RAW(16) PRIMARY KEY,
    codigo VARCHAR2(100 CHAR) NOT NULL,
    descripcion VARCHAR2(400 CHAR) NOT NULL,
    id_competencia RAW(16),
    CONSTRAINT uk_tipo_causa_codigo UNIQUE (codigo),
    CONSTRAINT fk_tipo_causa_competencia FOREIGN KEY (id_competencia) REFERENCES competencia (id_competencia)
);

CREATE TABLE estado_causa (
    id_estado_causa RAW(16) PRIMARY KEY,
    codigo VARCHAR2(100 CHAR) NOT NULL,
    descripcion VARCHAR2(400 CHAR) NOT NULL,
    CONSTRAINT uk_estado_causa_codigo UNIQUE (codigo)
);

CREATE TABLE tipo_participacion (
    id_tipo_participacion RAW(16) PRIMARY KEY,
    codigo VARCHAR2(100 CHAR) NOT NULL,
    descripcion VARCHAR2(400 CHAR) NOT NULL,
    CONSTRAINT uk_tipo_participacion_codigo UNIQUE (codigo)
);

CREATE TABLE tipo_recurso (
    codigo VARCHAR2(100 CHAR) PRIMARY KEY,
    descripcion VARCHAR2(400 CHAR) NOT NULL,
    codigo_padre VARCHAR2(100 CHAR),
    CONSTRAINT fk_tipo_recurso_padre FOREIGN KEY (codigo_padre) REFERENCES tipo_recurso (codigo)
);

CREATE TABLE clasificacion_seguridad (
    id_clasificacion RAW(16) PRIMARY KEY,
    codigo VARCHAR2(100 CHAR) NOT NULL,
    descripcion VARCHAR2(400 CHAR) NOT NULL,
    CONSTRAINT uk_clasificacion_codigo UNIQUE (codigo)
);

CREATE TABLE causa (
    id_causa RAW(16) PRIMARY KEY,
    id_creador RAW(16) NOT NULL,
    creado_en TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    id_version_vigente RAW(16),
    version_registro NUMBER(19,0) DEFAULT 0 NOT NULL,
    CONSTRAINT fk_causa_creador FOREIGN KEY (id_creador) REFERENCES usuario (id_usuario),
    CONSTRAINT ck_causa_version_registro CHECK (version_registro >= 0)
);

CREATE TABLE causa_version (
    id_causa_version RAW(16) PRIMARY KEY,
    id_causa RAW(16) NOT NULL,
    num_version NUMBER(19,0) NOT NULL,
    id_tribunal RAW(16) NOT NULL,
    id_competencia RAW(16) NOT NULL,
    id_tipo_causa RAW(16) NOT NULL,
    id_estado_causa RAW(16) NOT NULL,
    id_clasificacion RAW(16) NOT NULL,
    rit_cifrado BLOB NOT NULL,
    rit_nonce RAW(12) NOT NULL,
    ruc_cifrado BLOB,
    ruc_nonce RAW(12),
    caratula_cifrada BLOB NOT NULL,
    caratula_nonce RAW(12) NOT NULL,
    descripcion_cifrada BLOB,
    descripcion_nonce RAW(12),
    motivo_cifrado BLOB,
    motivo_nonce RAW(12),
    fecha_ingreso TIMESTAMP(6) WITH TIME ZONE,
    vigencia_desde TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    registrado_en TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    actor RAW(16) NOT NULL,
    id_clave RAW(16) NOT NULL,
    version_clave NUMBER(19,0) NOT NULL,
    version_aad NUMBER(10,0) NOT NULL,
    CONSTRAINT uk_causa_version_par UNIQUE (id_causa, id_causa_version),
    CONSTRAINT uk_causa_version_num UNIQUE (id_causa, num_version),
    CONSTRAINT fk_cv_causa FOREIGN KEY (id_causa) REFERENCES causa (id_causa),
    CONSTRAINT fk_cv_tribunal FOREIGN KEY (id_tribunal) REFERENCES tribunal (id_tribunal),
    CONSTRAINT fk_cv_competencia FOREIGN KEY (id_competencia) REFERENCES competencia (id_competencia),
    CONSTRAINT fk_cv_tipo FOREIGN KEY (id_tipo_causa) REFERENCES tipo_causa (id_tipo_causa),
    CONSTRAINT fk_cv_estado FOREIGN KEY (id_estado_causa) REFERENCES estado_causa (id_estado_causa),
    CONSTRAINT fk_cv_clasificacion FOREIGN KEY (id_clasificacion) REFERENCES clasificacion_seguridad (id_clasificacion),
    CONSTRAINT fk_cv_actor FOREIGN KEY (actor) REFERENCES usuario (id_usuario),
    CONSTRAINT fk_cv_clave FOREIGN KEY (id_clave) REFERENCES clave_referencia (id_clave),
    CONSTRAINT ck_cv_num CHECK (num_version > 0),
    CONSTRAINT ck_cv_nonce_ruc CHECK ((ruc_cifrado IS NULL AND ruc_nonce IS NULL) OR (ruc_cifrado IS NOT NULL AND ruc_nonce IS NOT NULL)),
    CONSTRAINT ck_cv_nonce_desc CHECK ((descripcion_cifrada IS NULL AND descripcion_nonce IS NULL) OR (descripcion_cifrada IS NOT NULL AND descripcion_nonce IS NOT NULL)),
    CONSTRAINT ck_cv_nonce_motivo CHECK ((motivo_cifrado IS NULL AND motivo_nonce IS NULL) OR (motivo_cifrado IS NOT NULL AND motivo_nonce IS NOT NULL))
);

CREATE INDEX ix_causa_version_ubicacion ON causa_version (id_tribunal, id_competencia, id_estado_causa);

ALTER TABLE causa ADD CONSTRAINT fk_causa_version_vigente
    FOREIGN KEY (id_causa, id_version_vigente)
    REFERENCES causa_version (id_causa, id_causa_version)
    DEFERRABLE INITIALLY DEFERRED;

CREATE TABLE persona (
    id_persona RAW(16) PRIMARY KEY,
    tipo VARCHAR2(20 CHAR) NOT NULL,
    creado_en TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    estado VARCHAR2(20 CHAR) NOT NULL,
    CONSTRAINT ck_persona_tipo CHECK (tipo IN ('NATURAL', 'JURIDICA')),
    CONSTRAINT ck_persona_estado CHECK (estado IN ('ACTIVO', 'CERRADO'))
);

CREATE TABLE persona_version (
    id_persona_version RAW(16) PRIMARY KEY,
    id_persona RAW(16) NOT NULL,
    num_version NUMBER(19,0) NOT NULL,
    rut_cifrado BLOB,
    rut_nonce RAW(12),
    nombres_cifrado BLOB,
    nombres_nonce RAW(12),
    apellidos_cifrado BLOB,
    apellidos_nonce RAW(12),
    razon_social_cifrada BLOB,
    razon_social_nonce RAW(12),
    nacimiento_cifrado BLOB,
    nacimiento_nonce RAW(12),
    motivo_cifrado BLOB,
    motivo_nonce RAW(12),
    vigencia_desde TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    registrado_en TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    actor RAW(16) NOT NULL,
    id_clave RAW(16) NOT NULL,
    version_clave NUMBER(19,0) NOT NULL,
    version_aad NUMBER(10,0) NOT NULL,
    CONSTRAINT uk_persona_version_par UNIQUE (id_persona, id_persona_version),
    CONSTRAINT uk_persona_version_num UNIQUE (id_persona, num_version),
    CONSTRAINT fk_pv_persona FOREIGN KEY (id_persona) REFERENCES persona (id_persona),
    CONSTRAINT fk_pv_actor FOREIGN KEY (actor) REFERENCES usuario (id_usuario),
    CONSTRAINT fk_pv_clave FOREIGN KEY (id_clave) REFERENCES clave_referencia (id_clave),
    CONSTRAINT ck_pv_num CHECK (num_version > 0)
);

CREATE TABLE causa_persona (
    id_causa_persona RAW(16) PRIMARY KEY,
    id_causa RAW(16) NOT NULL,
    id_persona RAW(16) NOT NULL,
    id_version_vigente RAW(16),
    estado VARCHAR2(20 CHAR) NOT NULL,
    creado_en TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_cp_par UNIQUE (id_causa_persona, id_persona),
    CONSTRAINT uk_cp_en_causa UNIQUE (id_causa, id_causa_persona),
    CONSTRAINT fk_cp_causa FOREIGN KEY (id_causa) REFERENCES causa (id_causa),
    CONSTRAINT fk_cp_persona FOREIGN KEY (id_persona) REFERENCES persona (id_persona),
    CONSTRAINT ck_cp_estado CHECK (estado IN ('ACTIVO', 'CERRADO'))
);

CREATE INDEX ix_causa_persona_par ON causa_persona (id_causa, id_persona);

CREATE TABLE causa_persona_version (
    id_causa_persona_version RAW(16) PRIMARY KEY,
    id_causa_persona RAW(16) NOT NULL,
    id_persona RAW(16) NOT NULL,
    id_persona_version RAW(16) NOT NULL,
    num_version NUMBER(19,0) NOT NULL,
    id_tipo_participacion RAW(16) NOT NULL,
    domicilio_cifrado BLOB,
    domicilio_nonce RAW(12),
    email_cifrado BLOB,
    email_nonce RAW(12),
    telefono_cifrado BLOB,
    telefono_nonce RAW(12),
    motivo_cifrado BLOB,
    motivo_nonce RAW(12),
    vigencia_desde TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    registrado_en TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    actor RAW(16) NOT NULL,
    id_clave RAW(16) NOT NULL,
    version_clave NUMBER(19,0) NOT NULL,
    version_aad NUMBER(10,0) NOT NULL,
    CONSTRAINT uk_cpv_num UNIQUE (id_causa_persona, num_version),
    CONSTRAINT uk_cpv_par UNIQUE (id_causa_persona, id_causa_persona_version),
    CONSTRAINT fk_cpv_participacion FOREIGN KEY (id_causa_persona, id_persona)
        REFERENCES causa_persona (id_causa_persona, id_persona),
    CONSTRAINT fk_cpv_civil FOREIGN KEY (id_persona, id_persona_version)
        REFERENCES persona_version (id_persona, id_persona_version),
    CONSTRAINT fk_cpv_tipo FOREIGN KEY (id_tipo_participacion) REFERENCES tipo_participacion (id_tipo_participacion),
    CONSTRAINT fk_cpv_actor FOREIGN KEY (actor) REFERENCES usuario (id_usuario),
    CONSTRAINT fk_cpv_clave FOREIGN KEY (id_clave) REFERENCES clave_referencia (id_clave),
    CONSTRAINT ck_cpv_num CHECK (num_version > 0)
);

ALTER TABLE causa_persona ADD CONSTRAINT fk_cp_version_vigente
    FOREIGN KEY (id_causa_persona, id_version_vigente)
    REFERENCES causa_persona_version (id_causa_persona, id_causa_persona_version)
    DEFERRABLE INITIALLY DEFERRED;

CREATE TABLE documento (
    id_documento RAW(16) PRIMARY KEY,
    id_causa RAW(16) NOT NULL,
    id_creador RAW(16) NOT NULL,
    creado_en TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    id_version_vigente RAW(16),
    CONSTRAINT uk_doc_en_causa UNIQUE (id_causa, id_documento),
    CONSTRAINT fk_doc_causa FOREIGN KEY (id_causa) REFERENCES causa (id_causa),
    CONSTRAINT fk_doc_creador FOREIGN KEY (id_creador) REFERENCES usuario (id_usuario)
);

CREATE TABLE documento_version (
    id_documento_version RAW(16) PRIMARY KEY,
    id_documento RAW(16) NOT NULL,
    id_causa RAW(16) NOT NULL,
    num_version NUMBER(19,0) NOT NULL,
    nombre_cifrado BLOB NOT NULL,
    nombre_nonce RAW(12) NOT NULL,
    contenido BLOB NOT NULL,
    dek_envuelta VARCHAR2(1024 CHAR) NOT NULL,
    nonce RAW(12) NOT NULL,
    id_clave RAW(16) NOT NULL,
    version_kek NUMBER(19,0) NOT NULL,
    formato NUMBER(10,0) NOT NULL,
    version_aad NUMBER(10,0) NOT NULL,
    id_clasificacion RAW(16) NOT NULL,
    actor RAW(16) NOT NULL,
    creado_en TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_dv_par UNIQUE (id_documento, id_documento_version),
    CONSTRAINT uk_dv_num UNIQUE (id_documento, num_version),
    CONSTRAINT fk_dv_documento FOREIGN KEY (id_causa, id_documento)
        REFERENCES documento (id_causa, id_documento),
    CONSTRAINT fk_dv_clave FOREIGN KEY (id_clave) REFERENCES clave_referencia (id_clave),
    CONSTRAINT fk_dv_clasificacion FOREIGN KEY (id_clasificacion) REFERENCES clasificacion_seguridad (id_clasificacion),
    CONSTRAINT fk_dv_actor FOREIGN KEY (actor) REFERENCES usuario (id_usuario),
    CONSTRAINT ck_dv_num CHECK (num_version > 0)
);

ALTER TABLE documento ADD CONSTRAINT fk_doc_version_vigente
    FOREIGN KEY (id_documento, id_version_vigente)
    REFERENCES documento_version (id_documento, id_documento_version)
    DEFERRABLE INITIALLY DEFERRED;

CREATE TABLE recurso_protegido (
    id_recurso RAW(16) PRIMARY KEY,
    id_causa RAW(16) NOT NULL,
    id_recurso_padre RAW(16),
    codigo_tipo VARCHAR2(100 CHAR) NOT NULL,
    id_clasificacion RAW(16) NOT NULL,
    id_causa_persona RAW(16),
    id_documento RAW(16),
    codigo_campo VARCHAR2(100 CHAR),
    estado VARCHAR2(20 CHAR) NOT NULL,
    CONSTRAINT uk_recurso_en_causa UNIQUE (id_causa, id_recurso),
    CONSTRAINT fk_recurso_causa FOREIGN KEY (id_causa) REFERENCES causa (id_causa),
    CONSTRAINT fk_recurso_padre FOREIGN KEY (id_causa, id_recurso_padre)
        REFERENCES recurso_protegido (id_causa, id_recurso),
    CONSTRAINT fk_recurso_tipo FOREIGN KEY (codigo_tipo) REFERENCES tipo_recurso (codigo),
    CONSTRAINT fk_recurso_clasificacion FOREIGN KEY (id_clasificacion) REFERENCES clasificacion_seguridad (id_clasificacion),
    CONSTRAINT fk_recurso_participacion FOREIGN KEY (id_causa, id_causa_persona)
        REFERENCES causa_persona (id_causa, id_causa_persona),
    CONSTRAINT fk_recurso_documento FOREIGN KEY (id_causa, id_documento)
        REFERENCES documento (id_causa, id_documento),
    CONSTRAINT ck_recurso_estado CHECK (estado IN ('ACTIVO', 'CERRADO')),
    CONSTRAINT ck_recurso_refs CHECK (
        (codigo_tipo = 'CAUSA' AND id_recurso_padre IS NULL AND id_causa_persona IS NULL AND id_documento IS NULL)
        OR (codigo_tipo = 'DOCUMENTO' AND id_documento IS NOT NULL AND id_causa_persona IS NULL)
        OR (codigo_tipo = 'PERSONA' AND id_causa_persona IS NOT NULL AND id_documento IS NULL)
        OR (codigo_tipo NOT IN ('CAUSA', 'DOCUMENTO', 'PERSONA'))
    )
);

CREATE UNIQUE INDEX ux_recurso_una_raiz ON recurso_protegido (
    CASE WHEN id_recurso_padre IS NULL THEN id_causa END
);

CREATE INDEX ix_recurso_padre ON recurso_protegido (id_causa, id_recurso_padre);

CREATE TABLE politica_reserva (
    id_politica RAW(16) PRIMARY KEY,
    codigo VARCHAR2(100 CHAR) NOT NULL,
    proposito VARCHAR2(400 CHAR) NOT NULL,
    id_version_publicada RAW(16),
    CONSTRAINT uk_politica_codigo UNIQUE (codigo)
);

CREATE TABLE politica_reserva_version (
    id_politica_version RAW(16) PRIMARY KEY,
    id_politica RAW(16) NOT NULL,
    num_version NUMBER(19,0) NOT NULL,
    estado VARCHAR2(20 CHAR) NOT NULL,
    hash_contenido RAW(32) NOT NULL,
    inicio TIMESTAMP(6) WITH TIME ZONE,
    fin TIMESTAMP(6) WITH TIME ZONE,
    id_autor RAW(16) NOT NULL,
    aprobado_en TIMESTAMP(6) WITH TIME ZONE,
    publicado_en TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT uk_prv_par UNIQUE (id_politica, id_politica_version),
    CONSTRAINT uk_prv_num UNIQUE (id_politica, num_version),
    CONSTRAINT fk_prv_politica FOREIGN KEY (id_politica) REFERENCES politica_reserva (id_politica),
    CONSTRAINT fk_prv_autor FOREIGN KEY (id_autor) REFERENCES usuario (id_usuario),
    CONSTRAINT ck_prv_estado CHECK (estado IN ('BORRADOR', 'APROBADA', 'PUBLICADA', 'RETIRADA')),
    CONSTRAINT ck_prv_num CHECK (num_version > 0),
    CONSTRAINT ck_prv_vigencia CHECK (fin IS NULL OR inicio IS NULL OR fin > inicio)
);

ALTER TABLE politica_reserva ADD CONSTRAINT fk_politica_publicada
    FOREIGN KEY (id_politica, id_version_publicada)
    REFERENCES politica_reserva_version (id_politica, id_politica_version)
    DEFERRABLE INITIALLY DEFERRED;

CREATE OR REPLACE TRIGGER trg_prv_publicada_inmutable
    BEFORE UPDATE ON politica_reserva_version
    FOR EACH ROW
BEGIN
    IF :OLD.estado = 'PUBLICADA'
       AND (:NEW.hash_contenido <> :OLD.hash_contenido
            OR :NEW.num_version <> :OLD.num_version
            OR :NEW.id_politica <> :OLD.id_politica
            OR :NEW.id_autor <> :OLD.id_autor) THEN
        RAISE_APPLICATION_ERROR(-20001, 'La version publicada no se reescribe');
    END IF;
END;
/

CREATE TABLE politica_alcance (
    id_politica_alcance RAW(16) PRIMARY KEY,
    id_politica_version RAW(16) NOT NULL,
    tipo VARCHAR2(30 CHAR) NOT NULL,
    id_competencia RAW(16),
    id_tribunal RAW(16),
    id_tipo_causa RAW(16),
    id_clasificacion RAW(16),
    codigo_tipo_recurso VARCHAR2(100 CHAR),
    id_causa RAW(16),
    id_recurso RAW(16),
    codigo_campo VARCHAR2(100 CHAR),
    CONSTRAINT fk_pa_version FOREIGN KEY (id_politica_version) REFERENCES politica_reserva_version (id_politica_version),
    CONSTRAINT fk_pa_competencia FOREIGN KEY (id_competencia) REFERENCES competencia (id_competencia),
    CONSTRAINT fk_pa_tribunal FOREIGN KEY (id_tribunal) REFERENCES tribunal (id_tribunal),
    CONSTRAINT fk_pa_tipo_causa FOREIGN KEY (id_tipo_causa) REFERENCES tipo_causa (id_tipo_causa),
    CONSTRAINT fk_pa_clasificacion FOREIGN KEY (id_clasificacion) REFERENCES clasificacion_seguridad (id_clasificacion),
    CONSTRAINT fk_pa_tipo_recurso FOREIGN KEY (codigo_tipo_recurso) REFERENCES tipo_recurso (codigo),
    CONSTRAINT fk_pa_causa FOREIGN KEY (id_causa) REFERENCES causa (id_causa),
    CONSTRAINT fk_pa_recurso FOREIGN KEY (id_causa, id_recurso) REFERENCES recurso_protegido (id_causa, id_recurso),
    CONSTRAINT ck_pa_tipo CHECK (tipo IN ('GLOBAL', 'COMPETENCIA', 'TRIBUNAL', 'TIPO_CAUSA', 'CLASIFICACION', 'CONJUNTO', 'CAUSA', 'RECURSO', 'CAMPO'))
);

CREATE TABLE regla_acceso (
    id_regla RAW(16) PRIMARY KEY,
    id_politica_version RAW(16),
    id_recurso RAW(16),
    id_causa RAW(16),
    tipo_destinatario VARCHAR2(20 CHAR) NOT NULL,
    id_usuario RAW(16),
    id_rol RAW(16),
    id_tribunal RAW(16),
    id_grupo RAW(16),
    id_ambito RAW(16) NOT NULL,
    efecto VARCHAR2(10 CHAR) NOT NULL,
    heredable NUMBER(1,0) NOT NULL,
    inicio TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    fin TIMESTAMP(6) WITH TIME ZONE,
    revocado_en TIMESTAMP(6) WITH TIME ZONE,
    otorgante RAW(16) NOT NULL,
    revocante RAW(16),
    motivo_cifrado BLOB,
    motivo_nonce RAW(12),
    id_regla_anterior RAW(16),
    id_clave RAW(16),
    CONSTRAINT fk_ra_politica FOREIGN KEY (id_politica_version) REFERENCES politica_reserva_version (id_politica_version),
    CONSTRAINT fk_ra_recurso FOREIGN KEY (id_causa, id_recurso) REFERENCES recurso_protegido (id_causa, id_recurso),
    CONSTRAINT fk_ra_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario),
    CONSTRAINT fk_ra_rol FOREIGN KEY (id_rol) REFERENCES rol (id_rol),
    CONSTRAINT fk_ra_tribunal FOREIGN KEY (id_tribunal) REFERENCES tribunal (id_tribunal),
    CONSTRAINT fk_ra_grupo FOREIGN KEY (id_grupo) REFERENCES grupo (id_grupo),
    CONSTRAINT fk_ra_ambito FOREIGN KEY (id_ambito) REFERENCES ambito (id_ambito),
    CONSTRAINT fk_ra_otorgante FOREIGN KEY (otorgante) REFERENCES usuario (id_usuario),
    CONSTRAINT fk_ra_revocante FOREIGN KEY (revocante) REFERENCES usuario (id_usuario),
    CONSTRAINT fk_ra_anterior FOREIGN KEY (id_regla_anterior) REFERENCES regla_acceso (id_regla),
    CONSTRAINT fk_ra_clave FOREIGN KEY (id_clave) REFERENCES clave_referencia (id_clave),
    CONSTRAINT ck_ra_efecto CHECK (efecto IN ('ALLOW', 'DENY')),
    CONSTRAINT ck_ra_heredable CHECK (heredable IN (0, 1)),
    CONSTRAINT ck_ra_vigencia CHECK (fin IS NULL OR fin > inicio),
    CONSTRAINT ck_ra_origen CHECK (id_recurso IS NOT NULL OR id_politica_version IS NOT NULL),
    CONSTRAINT ck_ra_motivo CHECK ((motivo_cifrado IS NULL AND motivo_nonce IS NULL) OR (motivo_cifrado IS NOT NULL AND motivo_nonce IS NOT NULL)),
    CONSTRAINT ck_ra_destinatario CHECK (
        (tipo_destinatario = 'USUARIO' AND id_usuario IS NOT NULL AND id_rol IS NULL AND id_tribunal IS NULL AND id_grupo IS NULL)
        OR (tipo_destinatario = 'ROL' AND id_rol IS NOT NULL AND id_usuario IS NULL AND id_tribunal IS NULL AND id_grupo IS NULL)
        OR (tipo_destinatario = 'TRIBUNAL' AND id_tribunal IS NOT NULL AND id_usuario IS NULL AND id_rol IS NULL AND id_grupo IS NULL)
        OR (tipo_destinatario = 'GRUPO' AND id_grupo IS NOT NULL AND id_usuario IS NULL AND id_rol IS NULL AND id_tribunal IS NULL)
        OR (tipo_destinatario = 'TODOS' AND id_usuario IS NULL AND id_rol IS NULL AND id_tribunal IS NULL AND id_grupo IS NULL)
    )
);

CREATE INDEX ix_regla_recurso_efecto ON regla_acceso (id_recurso, efecto);
CREATE INDEX ix_regla_politica_destinatario ON regla_acceso (id_politica_version, tipo_destinatario);

CREATE TABLE regla_acceso_permiso (
    id_regla RAW(16) NOT NULL,
    id_permiso RAW(16) NOT NULL,
    CONSTRAINT pk_regla_permiso PRIMARY KEY (id_regla, id_permiso),
    CONSTRAINT fk_rap_regla FOREIGN KEY (id_regla) REFERENCES regla_acceso (id_regla),
    CONSTRAINT fk_rap_permiso FOREIGN KEY (id_permiso) REFERENCES permiso (id_permiso)
);

CREATE TABLE regla_acceso_condicion (
    id_regla_condicion RAW(16) PRIMARY KEY,
    id_regla RAW(16) NOT NULL,
    tipo VARCHAR2(100 CHAR) NOT NULL,
    operador VARCHAR2(20 CHAR) NOT NULL,
    valor VARCHAR2(200 CHAR) NOT NULL,
    composicion VARCHAR2(10 CHAR) NOT NULL,
    CONSTRAINT fk_rac_regla FOREIGN KEY (id_regla) REFERENCES regla_acceso (id_regla),
    CONSTRAINT ck_rac_operador CHECK (operador IN ('IGUAL', 'DISTINTO', 'VIGENTE')),
    CONSTRAINT ck_rac_composicion CHECK (composicion IN ('AND', 'OR'))
);

CREATE TABLE autoridad_delegacion (
    id_autoridad RAW(16) PRIMARY KEY,
    id_usuario_rol RAW(16) NOT NULL,
    id_ambito RAW(16) NOT NULL,
    inicio TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    fin TIMESTAMP(6) WITH TIME ZONE,
    responsable RAW(16) NOT NULL,
    CONSTRAINT fk_ad_usuario_rol FOREIGN KEY (id_usuario_rol) REFERENCES usuario_rol (id_usuario_rol),
    CONSTRAINT fk_ad_ambito FOREIGN KEY (id_ambito) REFERENCES ambito (id_ambito),
    CONSTRAINT fk_ad_responsable FOREIGN KEY (responsable) REFERENCES usuario (id_usuario),
    CONSTRAINT ck_ad_vigencia CHECK (fin IS NULL OR fin > inicio)
);

CREATE TABLE delegacion_permiso (
    id_autoridad RAW(16) NOT NULL,
    id_permiso RAW(16) NOT NULL,
    CONSTRAINT pk_delegacion_permiso PRIMARY KEY (id_autoridad, id_permiso),
    CONSTRAINT fk_dp_autoridad FOREIGN KEY (id_autoridad) REFERENCES autoridad_delegacion (id_autoridad),
    CONSTRAINT fk_dp_permiso FOREIGN KEY (id_permiso) REFERENCES permiso (id_permiso)
);

CREATE TABLE solicitud_seguridad (
    id_solicitud RAW(16) PRIMARY KEY,
    id_solicitante RAW(16) NOT NULL,
    operacion VARCHAR2(100 CHAR) NOT NULL,
    payload_cifrado BLOB NOT NULL,
    payload_nonce RAW(12) NOT NULL,
    hash_canonico RAW(32) NOT NULL,
    estado VARCHAR2(20 CHAR) NOT NULL,
    expira_en TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    num_revision NUMBER(19,0) NOT NULL,
    resultado VARCHAR2(100 CHAR),
    idempotency_key VARCHAR2(100 CHAR) NOT NULL,
    id_clave RAW(16) NOT NULL,
    CONSTRAINT uk_solicitud_idempotencia UNIQUE (idempotency_key),
    CONSTRAINT fk_ss_solicitante FOREIGN KEY (id_solicitante) REFERENCES usuario (id_usuario),
    CONSTRAINT fk_ss_clave FOREIGN KEY (id_clave) REFERENCES clave_referencia (id_clave),
    CONSTRAINT ck_ss_estado CHECK (estado IN ('PENDIENTE', 'APROBADA', 'RECHAZADA', 'EJECUTADA', 'EXPIRADA'))
);

CREATE TABLE solicitud_aprobacion (
    id_aprobacion RAW(16) PRIMARY KEY,
    id_solicitud RAW(16) NOT NULL,
    id_aprobador RAW(16) NOT NULL,
    decision VARCHAR2(20 CHAR) NOT NULL,
    hash_version RAW(32) NOT NULL,
    num_version NUMBER(19,0) NOT NULL,
    decidido_en TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    motivo_cifrado BLOB,
    motivo_nonce RAW(12),
    CONSTRAINT fk_sa_solicitud FOREIGN KEY (id_solicitud) REFERENCES solicitud_seguridad (id_solicitud),
    CONSTRAINT fk_sa_aprobador FOREIGN KEY (id_aprobador) REFERENCES usuario (id_usuario),
    CONSTRAINT ck_sa_decision CHECK (decision IN ('APROBADA', 'RECHAZADA')),
    CONSTRAINT ck_sa_motivo CHECK ((motivo_cifrado IS NULL AND motivo_nonce IS NULL) OR (motivo_cifrado IS NOT NULL AND motivo_nonce IS NOT NULL))
);

CREATE OR REPLACE TRIGGER trg_sa_no_autoaprobacion
    BEFORE INSERT OR UPDATE ON solicitud_aprobacion
    FOR EACH ROW
DECLARE
    v_solicitante RAW(16);
BEGIN
    SELECT id_solicitante INTO v_solicitante
      FROM solicitud_seguridad
     WHERE id_solicitud = :NEW.id_solicitud;
    IF v_solicitante = :NEW.id_aprobador THEN
        RAISE_APPLICATION_ERROR(-20002, 'El solicitante no aprueba su propia solicitud');
    END IF;
END;
/

CREATE TABLE politica_aprobacion (
    id_politica_aprobacion RAW(16) PRIMARY KEY,
    operacion VARCHAR2(100 CHAR) NOT NULL,
    id_ambito RAW(16) NOT NULL,
    condicion VARCHAR2(400 CHAR) NOT NULL,
    num_version NUMBER(19,0) NOT NULL,
    inicio TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    fin TIMESTAMP(6) WITH TIME ZONE,
    exige_independencia NUMBER(1,0) NOT NULL,
    CONSTRAINT fk_pap_ambito FOREIGN KEY (id_ambito) REFERENCES ambito (id_ambito),
    CONSTRAINT ck_pap_vigencia CHECK (fin IS NULL OR fin > inicio),
    CONSTRAINT ck_pap_independencia CHECK (exige_independencia IN (0, 1)),
    CONSTRAINT ck_pap_version CHECK (num_version > 0)
);

CREATE TABLE indice_ciego (
    id_indice RAW(16) PRIMARY KEY,
    id_recurso RAW(16) NOT NULL,
    id_causa RAW(16) NOT NULL,
    num_version_datos NUMBER(19,0) NOT NULL,
    id_persona_version RAW(16),
    id_persona RAW(16),
    campo VARCHAR2(100 CHAR) NOT NULL,
    hmac RAW(32) NOT NULL,
    id_clave RAW(16) NOT NULL,
    version_clave NUMBER(19,0) NOT NULL,
    version_normalizacion NUMBER(10,0) NOT NULL,
    CONSTRAINT uk_indice_ciego UNIQUE (id_recurso, num_version_datos, campo, id_clave, version_clave, version_normalizacion),
    CONSTRAINT fk_ic_recurso FOREIGN KEY (id_causa, id_recurso) REFERENCES recurso_protegido (id_causa, id_recurso),
    CONSTRAINT fk_ic_civil FOREIGN KEY (id_persona, id_persona_version) REFERENCES persona_version (id_persona, id_persona_version),
    CONSTRAINT fk_ic_clave FOREIGN KEY (id_clave) REFERENCES clave_referencia (id_clave),
    CONSTRAINT ck_ic_civil CHECK ((id_persona IS NULL AND id_persona_version IS NULL) OR (id_persona IS NOT NULL AND id_persona_version IS NOT NULL))
);

CREATE INDEX ix_indice_ciego_hmac ON indice_ciego (campo, id_clave, version_clave, version_normalizacion, hmac);

CREATE TABLE security_revision (
    id_control NUMBER(1,0) PRIMARY KEY,
    generacion NUMBER(19,0) NOT NULL,
    num_revision NUMBER(19,0) NOT NULL,
    actualizado_en TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    operacion VARCHAR2(100 CHAR) NOT NULL,
    CONSTRAINT ck_sr_fila CHECK (id_control = 1),
    CONSTRAINT ck_sr_numeros CHECK (generacion > 0 AND num_revision >= 0)
);

CREATE TABLE historial_seguridad (
    id_historial RAW(16) PRIMARY KEY,
    tipo_entidad VARCHAR2(100 CHAR) NOT NULL,
    id_entidad RAW(16) NOT NULL,
    version_antes NUMBER(19,0),
    version_despues NUMBER(19,0),
    actor RAW(16) NOT NULL,
    ocurrido_en TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    motivo_cifrado BLOB,
    motivo_nonce RAW(12),
    generacion NUMBER(19,0) NOT NULL,
    num_revision NUMBER(19,0) NOT NULL,
    CONSTRAINT fk_hs_actor FOREIGN KEY (actor) REFERENCES usuario (id_usuario),
    CONSTRAINT ck_hs_motivo CHECK ((motivo_cifrado IS NULL AND motivo_nonce IS NULL) OR (motivo_cifrado IS NOT NULL AND motivo_nonce IS NOT NULL))
);

CREATE TABLE operacion_criptografica (
    id_operacion RAW(16) PRIMARY KEY,
    tipo VARCHAR2(30 CHAR) NOT NULL,
    estado VARCHAR2(20 CHAR) NOT NULL,
    conteo NUMBER(19,0) DEFAULT 0 NOT NULL,
    version_clave NUMBER(19,0) NOT NULL,
    checkpoint VARCHAR2(200 CHAR),
    evidencia VARCHAR2(200 CHAR),
    iniciado_en TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    cerrado_en TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT ck_oc_tipo CHECK (tipo IN ('ROTACION', 'REWRAP', 'REINDEXACION')),
    CONSTRAINT ck_oc_estado CHECK (estado IN ('PENDIENTE', 'EN_CURSO', 'COMPLETADA', 'BLOQUEADA')),
    CONSTRAINT ck_oc_conteo CHECK (conteo >= 0)
);

CREATE TABLE respaldo_recuperacion (
    id_respaldo RAW(16) PRIMARY KEY,
    inventario VARCHAR2(400 CHAR) NOT NULL,
    hash_manifiesto RAW(32) NOT NULL,
    version_esquema VARCHAR2(100 CHAR) NOT NULL,
    version_clave NUMBER(19,0),
    rpo_minutos NUMBER(10,0),
    rto_minutos NUMBER(10,0),
    verificado_en TIMESTAMP(6) WITH TIME ZONE,
    estado VARCHAR2(20 CHAR) NOT NULL,
    CONSTRAINT ck_rr_estado CHECK (estado IN ('REGISTRADO', 'VERIFICADO', 'RECHAZADO'))
);
