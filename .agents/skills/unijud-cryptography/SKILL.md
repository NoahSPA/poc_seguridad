---
name: unijud-cryptography
description: Diseña y verifica cifrado envelope AES-GCM, proveedor de claves, rotación y protección de datos reservados en UNIJUD.
---

# unijud-cryptography

## Reglas compartidas
Lee las instrucciones AGENTS.md aplicables y, desde la raíz, SECURITY.md, docs/BASES-CONCURSO.md y docs/IMPLEMENTATION-PLAN.md (si están disponibles). No sustituyas decisiones aprobadas por propuestas. Solo entorno PoC aislado, datos sintéticos y recursos autorizados. No usar credenciales ni sistemas reales; no enviar información institucional a terceros. Registra bloqueos y no inventes evidencia. Respeta cambios ajenos. No desactives seguridad para conseguir pruebas verdes. No ejecutes acciones destructivas ni instalaciones externas sin autorización. Consulta las fuentes oficiales antes de afirmar versiones o requisitos normativos exactos.

## Procedimiento
1. Usa bibliotecas criptográficas estándar, nunca primitivas propias. Envelope AES-256-GCM con DEK por objeto/versión, nonce único bajo cada clave, AAD estable que vincule recurso y contexto, autenticación antes de liberar contenido y wrapping estándar.
2. Mantén KEK fuera de BD y Git; inyección externa y KeyProvider adaptable a KMS/HSM. No uses secretos de ejemplo como valores reales. Documenta versiones de claves, formato criptográfico, rotación y recuperación.
3. Descifra únicamente después de una autorización válida; no persistir texto plano reservado ni registrar claves, contenido o credenciales. Ante fallo de integridad o claves, no entregar contenido.
4. Verifica lectura de fixtures cifrados desde una cuenta BD aislada sin claves, rechazo de datos alterados en pruebas unitarias, rotación y ausencia de texto plano persistido. Mantén las pruebas dentro de la PoC.
5. Documenta límites: no equivale a protección frente a control completo del servidor ni garantiza identidad de un DBA. Revisa NIST y OWASP aplicables.

## Salida
ADR criptográfico, implementación, pruebas, manual de rotación y evidencia sanitizada. No declares seguridad solo por comprobar que existe ciphertext.
