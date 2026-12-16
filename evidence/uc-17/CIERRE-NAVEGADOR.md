# UC-17 · Cierre de sesión en el navegador

Estado: **VERIFICADO** en el navegador contra el backend de `https://127.0.0.1:8443`. No hay revisión independiente.

## Entorno

- Fecha: 2026-12-15T20:40:00Z.
- Pantalla: `ng serve` del código vigente en `http://127.0.0.1:4211`, Node 24.24.0, proxy al backend local.
- Cuenta sintética: `consulta-demo`.
- Los estáticos publicados en `https://127.0.0.1:4200/main.js` y `https://127.0.0.1:8443/main.js` todavía no contienen `localStorage.clear`. Esta corrida no usa esos paquetes.

## Qué se hizo

1. Inicio de sesión con TOTP vigente.
2. Se escribieron una clave en `localStorage`, otra en `sessionStorage` y una cookie legible por script.
3. Se pulsó **Cerrar sesión**.

## Resultado

- La pantalla volvió a **Iniciar sesión** y mostró la respuesta `204`.
- `localStorage.length` quedó en 0.
- `sessionStorage.length` quedó en 0.
- `document.cookie` quedó vacío.
- `GET /api/v1/sesion` con la cookie del navegador respondió `401`.

La cookie de sesión es `HttpOnly`. El script no la lee. El `401` muestra que el logout del servidor dejó de aceptarla.
