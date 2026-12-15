import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'publica' },
  { path: 'publica', loadComponent: () => import('./features/causa/publica/publica.page').then((m) => m.PublicaPage) },
  { path: 'alta-publica', loadComponent: () => import('./features/causa/publica/alta-publica.page').then((m) => m.AltaPublicaPage) },
  { path: 'reservada', loadComponent: () => import('./features/causa/reservada/reservada.page').then((m) => m.ReservadaPage) },
  { path: 'alta-reservada', loadComponent: () => import('./features/causa/reservada/alta-reservada.page').then((m) => m.AltaReservadaPage) },
  { path: 'verificacion', loadComponent: () => import('./features/documento/verificacion.page').then((m) => m.VerificacionPage) },
  { path: 'descarga', loadComponent: () => import('./features/documento/descarga.page').then((m) => m.DescargaPage) },
  { path: 'delegacion', loadComponent: () => import('./features/delegacion/delegacion.page').then((m) => m.DelegacionPage) },
  { path: 'revocacion', loadComponent: () => import('./features/delegacion/revocacion.page').then((m) => m.RevocacionPage) },
  { path: 'simulacion', loadComponent: () => import('./features/delegacion/simulacion.page').then((m) => m.SimulacionPage) },
  { path: 'excepcional', loadComponent: () => import('./features/delegacion/excepcional.page').then((m) => m.ExcepcionalPage) },
  { path: 'auditoria', loadComponent: () => import('./features/auditoria/auditoria.page').then((m) => m.AuditoriaPage) },
];
