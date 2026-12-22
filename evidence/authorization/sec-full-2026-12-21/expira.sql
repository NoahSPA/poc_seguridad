UPDATE regla_acceso SET fin = inicio + INTERVAL '1' SECOND WHERE id_usuario = (SELECT id_usuario FROM usuario WHERE subject = 'lector-laboral') AND fin IS NULL AND efecto = 'ALLOW';
COMMIT;
EXIT
