CREATE OR REPLACE TRIGGER trg_aud_append_only
    BEFORE UPDATE OR DELETE ON auditoria_seguridad
    FOR EACH ROW
BEGIN
    RAISE_APPLICATION_ERROR(-20003, 'La auditoria no se modifica ni se borra');
END;
/
