import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'inicio' },
  { path: 'inicio', loadComponent: () => import('./features/cuenta/inicio.page').then((m) => m.InicioPage) },
  { path: 'consulta', loadComponent: () => import('./features/causa/publica/publica.page').then((m) => m.PublicaPage) },
  { path: 'alta', loadComponent: () => import('./features/causa/publica/alta-publica.page').then((m) => m.AltaPublicaPage) },
  { path: 'modificar', loadComponent: () => import('./features/causa/reservada/reservada.page').then((m) => m.ReservadaPage) },
  { path: 'reservar', loadComponent: () => import('./features/causa/reservada/alta-reservada.page').then((m) => m.AltaReservadaPage) },
  { path: 'levantar', loadComponent: () => import('./features/documento/verificacion.page').then((m) => m.VerificacionPage) },
  { path: 'documentos', loadComponent: () => import('./features/documento/descarga.page').then((m) => m.DescargaPage) },
  { path: 'descargar', loadComponent: () => import('./features/documento/documento-contenido.page').then((m) => m.DocumentoContenidoPage) },
  { path: 'autorizar', loadComponent: () => import('./features/delegacion/delegacion.page').then((m) => m.DelegacionPage) },
  { path: 'revocar', loadComponent: () => import('./features/delegacion/revocacion.page').then((m) => m.RevocacionPage) },
  { path: 'simular', loadComponent: () => import('./features/delegacion/simulacion.page').then((m) => m.SimulacionPage) },
  { path: 'reglas', loadComponent: () => import('./features/delegacion/excepcional.page').then((m) => m.ExcepcionalPage) },
  { path: 'roles', loadComponent: () => import('./features/modelo/rol.page').then((m) => m.RolPage) },
  { path: 'definir-rol', loadComponent: () => import('./features/modelo/definir-rol.page').then((m) => m.DefinirRolPage) },
  { path: 'cierre', loadComponent: () => import('./features/modelo/cierre.page').then((m) => m.CierrePage) },
  { path: 'cuentas', loadComponent: () => import('./features/modelo/cuenta.page').then((m) => m.CuentaPage) },
  { path: 'baja', loadComponent: () => import('./features/modelo/baja.page').then((m) => m.BajaPage) },
  { path: 'permisos', loadComponent: () => import('./features/modelo/permiso.page').then((m) => m.PermisoPage) },
  { path: 'auditoria', loadComponent: () => import('./features/auditoria/auditoria.page').then((m) => m.AuditoriaPage) },
];
