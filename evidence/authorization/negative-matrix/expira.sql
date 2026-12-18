UPDATE delegacion_causa SET expira = inicio + INTERVAL '1' SECOND WHERE beneficiario = 'consulta-demo' AND rit = 'C-310-2026';
COMMIT;
EXIT
