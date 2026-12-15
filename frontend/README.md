# Frontend UNIJUD

Interfaz Angular de la PoC en `frontend/`. La pantalla utiliza un proxy de mismo origen para las llamadas a `/api`. La sesión y la consulta necesitan un backend HTTPS disponible.

Desde la raíz, `.\frontend\start.ps1 -Mode Local` usa Node 24.24.0, npm y el lockfile. Para Docker usa `.\frontend\start.ps1 -Mode Docker`. Abre `https://127.0.0.1:4200/`. Puedes fijar `UNIJUD_FRONTEND_PORT` y `UNIJUD_BACKEND_URL` antes de iniciar. El destino en Docker debe ser alcanzable desde el contenedor.

Desde `frontend/` con el Node indicado, ejecuta `npm ci`, `npm start` o `npm run build`. El build produce `dist/unijud/browser`. La verificación de repositorio se ejecuta desde la raíz con `.\scripts\start.ps1 -BuildOnly`.

Los logs quedan en la consola local y `.poc/runtime/`. Para Docker, desde la raíz, usa `docker --context desktop-linux compose -f docker/compose/ui.yaml logs frontend`. Detén desde la raíz con `.\stop.ps1 -Mode Local -Component Frontend`, o cambia el modo a Docker. Ante errores de proxy, comprueba la salud y el origen HTTPS del backend. [Guía Rápida](../docs/operations/GUIA-RAPIDA.md#7-frontend-independiente)
