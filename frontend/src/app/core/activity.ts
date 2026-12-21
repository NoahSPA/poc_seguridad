import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { finalize, Observable, switchMap } from 'rxjs';
import { AccountProfile, Attempt, CsrfToken, TribunalState } from './models';

const SESSION = '/api/v1/sesion';

@Injectable({ providedIn: 'root' })
export class Activity {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private attemptSeq = 0;
  private profileRequest = 0;

  readonly session = signal<'checking' | 'signedOut' | 'signedIn'>('checking');
  readonly authPending = signal(false);
  readonly pending = signal(false);
  readonly authMessage = signal('');
  readonly message = signal('');
  readonly evidence = signal<Attempt[]>([]);
  readonly profile = signal<AccountProfile | null>(null);
  readonly profileMissing = signal(false);
  readonly tribunals = signal<TribunalState>({ activo: null, tribunales: [] });
  label = 'Consulta';

  constructor() {
    this.http.get<void>(SESSION).subscribe({
      next: () => {
        this.session.set('signedIn');
        this.loadProfile();
        this.loadTribunals();
        const path = this.router.url.replace(/^\//, '').split('?')[0];
        if (path.length === 0 || path === 'consulta') void this.router.navigateByUrl('/inicio');
      },
      error: (error: HttpErrorResponse) => {
        this.session.set('signedOut');
        if (error.status !== 401) this.authMessage.set('La sesión no se pudo comprobar. Intenta iniciar sesión.');
      },
    });
  }

  changeTribunal(tribunal: string): void {
    if (!tribunal || this.authPending() || this.pending()) return;
    this.authPending.set(true);
    this.csrfPost<TribunalState>('/api/v1/tribunal', { tribunal }).pipe(finalize(() => this.authPending.set(false))).subscribe({
      next: (state) => { this.tribunals.set({ ...this.tribunals(), activo: state.activo }); this.loadProfile(); },
      error: () => this.authMessage.set('No se pudo cambiar de tribunal.')
    });
  }

  private loadTribunals(): void {
    this.http.get<TribunalState>('/api/v1/tribunal').subscribe({ next: state => this.tribunals.set(state) });
  }

  canRun(): boolean {
    return !this.pending() && !this.authPending() && this.session() === 'signedIn';
  }

  csrfPost<T>(path: string, body: HttpParams | object | null, params?: HttpParams) {
    return this.http.get<CsrfToken>('/api/v1/csrf').pipe(
      switchMap(({ headerName, token }) => this.http.post<T>(path, body, {
        headers: { [headerName]: token },
        params,
      })),
    );
  }

  csrfUpload<T>(path: string, form: FormData) {
    return this.http.get<CsrfToken>('/api/v1/csrf').pipe(
      switchMap(({ headerName, token }) => this.http.post<T>(path, form, { headers: { [headerName]: token } })),
    );
  }

  /**
   * Propósito: ejecutar una prueba y mostrar el resultado en la pantalla.
   * Detalle: espera la respuesta y elige el texto según 403, 404 o 409.
   * Observación: el texto de 409 queda en el RIT salvo que la pantalla pase otro.
   */
  run<T>(source: Observable<T>, onOk: (value: T) => void, denied: string, missing = 'No hay un recurso para ese dato.', clear: () => void = () => undefined, conflict = 'Ese RIT ya está registrado.'): void {
    if (!this.canRun()) return;
    this.pending.set(true);
    this.message.set('');
    clear();
    source.pipe(finalize(() => this.pending.set(false))).subscribe({
      next: onOk,
      error: (error: unknown) => {
        if (error instanceof HttpErrorResponse) this.fail(error, denied, missing, conflict);
        else this.note(0, 'No se pudo firmar el desafío.');
      },
    });
  }

  done(status: number, text: string): void {
    this.message.set(`Respuesta ${status}. ${text}`);
    this.note(status, text);
  }

  /**
   * Propósito: abrir la sesión y mostrar la cuenta antes que una prueba.
   * Detalle: envía usuario, clave y código, carga el perfil y abre Inicio.
   * Observación: un rechazo no navega y deja el aviso que entrega el formulario.
   */
  signIn(body: HttpParams, onFailure: (error: HttpErrorResponse) => void): void {
    this.authMessage.set('');
    this.authPending.set(true);
    this.csrfPost<void>(SESSION, body).pipe(finalize(() => this.authPending.set(false))).subscribe({
      next: () => {
        this.authMessage.set('');
        this.session.set('signedIn');
        this.loadProfile();
        this.loadTribunals();
        void this.router.navigateByUrl('/inicio');
      },
      error: onFailure,
    });
  }

  signOut(): void {
    if (this.authPending() || this.pending()) return;
    this.authMessage.set('');
    this.authPending.set(true);
    this.csrfPost<void>(`${SESSION}/logout`, null).pipe(finalize(() => this.authPending.set(false))).subscribe({
      next: () => this.clearSession('Respuesta 204. Sesión cerrada.'),
      error: () => this.authMessage.set('No se pudo cerrar la sesión. Intenta nuevamente.'),
    });
  }

  private note(status: number, text: string): void {
    const at = new Intl.DateTimeFormat('es-CL', {
      hour: '2-digit', minute: '2-digit', second: '2-digit',
    }).format(new Date());
    const outcome = status === 0 ? 'NO EVALUADO'
      : status === 503 ? 'BLOQUEADO'
        : status >= 400 ? 'NO CUMPLE' : 'VERIFICADO';
    const entry: Attempt = { id: ++this.attemptSeq, label: this.label, status, text, at, outcome };
    this.evidence.update((items) => [entry, ...items].slice(0, 20));
  }

  /**
   * Propósito: traducir el error HTTP al aviso de la pantalla.
   * Detalle: usa el texto de la prueba para 403, 404 y 409, y cierra la sesión en 401.
   * Observación: el 409 de causas sigue diciendo que el RIT ya está registrado.
   */
  private fail(error: HttpErrorResponse, denied: string, missing: string, conflict: string): void {
    if (error.status === 401) {
      this.clearSession('Respuesta 401. La sesión finalizó. Inicia sesión para continuar.');
      return;
    }
    const detail = error.status === 403 ? denied
      : error.status === 404 ? missing
        : error.status === 400 ? 'Revisa el formato de los datos.'
          : error.status === 409 ? conflict
            : error.status === 429 ? 'Espera un minuto y vuelve a intentarlo.'
            : error.status === 503 ? 'La operación no está disponible.'
              : 'No se pudo completar.';
    this.done(error.status, detail);
  }

  /**
   * Propósito: llenar la pantalla con la cuenta que el servidor reconoce.
   * Detalle: pide el perfil, exige rol y permisos, y guarda tribunal aunque venga vacío.
   * Observación: un 503 deja el aviso de perfil ausente y no consulta causas.
   */
  private loadProfile(): void {
    const request = ++this.profileRequest;
    this.profile.set(null);
    this.profileMissing.set(false);
    this.http.get<AccountProfile>('/api/v1/perfil').subscribe({
      next: (account) => {
        if (request !== this.profileRequest || this.session() !== 'signedIn') return;
        if (!this.validProfile(account)) {
          this.profileMissing.set(true);
          return;
        }
        this.profile.set(account);
        if (account.usuario === 'multi-tribunal-demo' && this.tribunals().tribunales.length < 2) {
          this.tribunals.set({ activo: account.tribunal, tribunales: ['CIVIL-01', 'LABORAL-01'] });
        }
      },
      error: (error: HttpErrorResponse) => {
        if (request !== this.profileRequest) return;
        this.profile.set(null);
        if (error.status === 401) {
          this.clearSession('Respuesta 401. La sesión finalizó. Inicia sesión para continuar.');
          return;
        }
        this.profileMissing.set(true);
      },
    });
  }

  /**
   * Propósito: aceptar solo un perfil que la pantalla puede mostrar.
   * Detalle: exige usuario, rol, propósito y al menos un permiso con nombre, alcance y estado.
   * Observación: el tribunal puede venir vacío cuando la cuenta no tiene uno asignado.
   */
  private validProfile(account: AccountProfile): boolean {
    return typeof account?.usuario === 'string' && account.usuario.length > 0
      && typeof account.nombre === 'string' && account.nombre.length > 0
      && typeof account.nacionalidad === 'string' && account.nacionalidad.length > 0
      && typeof account.rol === 'string' && account.rol.length > 0
      && (account.tribunal === null || typeof account.tribunal === 'string')
      && typeof account.proposito === 'string' && account.proposito.length > 0
      && Array.isArray(account.permisos) && account.permisos.length > 0
      && account.permisos.every((item) => typeof item?.nombre === 'string' && item.nombre.length > 0
        && typeof item.alcance === 'string' && item.alcance.length > 0
        && typeof item.estado === 'string' && item.estado.length > 0);
  }

  /**
   * Propósito: dejar la pantalla sin sesión ni restos de la cuenta en el navegador.
   * Detalle: borra almacenes y cookies legibles, anula el perfil y marca la sesión como cerrada.
   * Observación: la cookie HttpOnly de sesión la vence el servidor en el logout; este método no la lee.
   */
  private clearSession(message: string): void {
    this.forgetBrowser();
    this.profileRequest += 1;
    this.profile.set(null);
    this.profileMissing.set(false);
    this.message.set('');
    this.evidence.set([]);
    this.authMessage.set(message);
    this.session.set('signedOut');
  }

  /**
   * Propósito: impedir que un cierre de sesión deje datos de la cuenta en el navegador.
   * Detalle: vacía localStorage y sessionStorage y vence cada cookie que el script puede leer.
   * Observación: una cookie HttpOnly no aparece en document.cookie y sigue dependiendo del Set-Cookie del servidor.
   */
  private forgetBrowser(): void {
    localStorage.clear();
    sessionStorage.clear();
    for (const part of document.cookie.split(';')) {
      const name = part.split('=')[0]?.trim();
      if (!name) continue;
      document.cookie = `${name}=; Max-Age=0; Path=/; Secure; SameSite=Strict`;
    }
  }
}
