import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { finalize, Observable, switchMap } from 'rxjs';
import { AccountProfile, Attempt, CsrfToken } from './models';

const SESSION = '/api/v1/sesion';

@Injectable({ providedIn: 'root' })
export class Activity {
  private readonly http = inject(HttpClient);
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
  label = 'Pública';

  constructor() {
    this.http.get<void>(SESSION).subscribe({
      next: () => {
        this.session.set('signedIn');
        this.loadProfile();
      },
      error: (error: HttpErrorResponse) => {
        this.session.set('signedOut');
        if (error.status !== 401) this.authMessage.set('La sesión no se pudo comprobar. Intenta iniciar sesión.');
      },
    });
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

  run<T>(source: Observable<T>, onOk: (value: T) => void, denied: string, missing = 'No hay un recurso para ese dato.', clear: () => void = () => undefined): void {
    if (!this.canRun()) return;
    this.pending.set(true);
    this.message.set('');
    clear();
    source.pipe(finalize(() => this.pending.set(false))).subscribe({
      next: onOk,
      error: (error: unknown) => {
        if (error instanceof HttpErrorResponse) this.fail(error, denied, missing);
        else this.note(0, 'No se pudo firmar el desafío.');
      },
    });
  }

  done(status: number, text: string): void {
    this.message.set(`Respuesta ${status}. ${text}`);
    this.note(status, text);
  }

  signIn(body: HttpParams, onFailure: (error: HttpErrorResponse) => void): void {
    this.authMessage.set('');
    this.authPending.set(true);
    this.csrfPost<void>(SESSION, body).pipe(finalize(() => this.authPending.set(false))).subscribe({
      next: () => {
        this.authMessage.set('');
        this.session.set('signedIn');
        this.loadProfile();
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
    const entry: Attempt = { id: ++this.attemptSeq, label: this.label, status, text, at };
    this.evidence.update((items) => [entry, ...items].slice(0, 20));
  }

  private fail(error: HttpErrorResponse, denied: string, missing: string): void {
    if (error.status === 401) {
      this.clearSession('Respuesta 401. La sesión finalizó. Inicia sesión para continuar.');
      return;
    }
    const detail = error.status === 403 ? denied
      : error.status === 404 ? missing
        : error.status === 400 ? 'Revisa el formato de los datos.'
          : error.status === 409 ? 'Ese RIT ya está registrado.'
            : error.status === 429 ? 'Espera un minuto y vuelve a intentarlo.'
            : error.status === 503 ? 'La operación no está disponible.'
              : 'No se pudo completar.';
    this.done(error.status, detail);
  }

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

  private validProfile(account: AccountProfile): boolean {
    return typeof account?.usuario === 'string' && account.usuario.length > 0
      && typeof account.rol === 'string' && account.rol.length > 0
      && (account.tribunal === null || typeof account.tribunal === 'string')
      && typeof account.proposito === 'string' && account.proposito.length > 0
      && Array.isArray(account.permisos) && account.permisos.length > 0
      && account.permisos.every((item) => typeof item?.nombre === 'string' && item.nombre.length > 0
        && typeof item.alcance === 'string' && item.alcance.length > 0
        && typeof item.estado === 'string' && item.estado.length > 0);
  }

  private clearSession(message: string): void {
    this.profileRequest += 1;
    this.profile.set(null);
    this.profileMissing.set(false);
    this.message.set('');
    this.evidence.set([]);
    this.authMessage.set(message);
    this.session.set('signedOut');
  }
}
