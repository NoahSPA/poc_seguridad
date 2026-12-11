import { HttpClient, HttpErrorResponse, HttpParams, HttpResponse } from '@angular/common/http';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize, from, Observable, switchMap } from 'rxjs';
import { importEd25519, importEd25519Bytes, signUtf8 } from './possession';

interface PublicCase {
  rit: string;
  tipoProcedimiento: string;
  tribunal: string;
  estado: string;
}

interface CsrfToken {
  headerName: string;
  token: string;
}

interface Challenge {
  mensaje: string;
  expira: string;
}

interface Receipt {
  id: string;
  rit: string;
  beneficiario: string;
  inicio: string;
  expira: string;
}

interface SimulationFixture {
  modo: string;
  ejemplo: string;
}

interface AuditEvent {
  id: string;
  ocurridoEn: string;
  usuario: string;
  accion: string;
  recurso: string | null;
  resultado: string;
  ip: string | null;
  dispositivoRef: string | null;
  delegacionId: string | null;
}

interface GrantBody {
  rit: string;
  beneficiario: string;
  duracionMinutos: number;
  motivo: string;
  ticket?: string;
}

const SESSION = '/api/v1/sesion';
const TASKS = [
  { id: 'publica', label: 'Pública', title: 'Consulta pública', hint: 'Prueba C-100-2026 u O-200-2026.' },
  { id: 'reservada', label: 'Reservada', title: 'Acceso reservado', hint: 'Prueba C-310-2026. Otra sesión recibe denegación.' },
  { id: 'verificacion', label: 'Verificar', title: 'Verificar documento', hint: 'El servidor autentica el sobre y responde vacío.' },
  { id: 'descarga', label: 'Descargar', title: 'Descarga protegida', hint: 'Firma el desafío con la clave privada de la cuenta.' },
  { id: 'delegacion', label: 'Delegar', title: 'Delegar lectura', hint: 'lector-civil concede C-310-2026 a consulta-demo.' },
  { id: 'revocacion', label: 'Revocar', title: 'Revocar permiso', hint: 'El otorgante confirma la revocación.' },
  { id: 'simulacion', label: 'Simulación', title: 'Simulación', hint: 'soporte-demo recibe el ejemplo sintético.' },
  { id: 'excepcional', label: 'Excepcional', title: 'Acceso excepcional', hint: 'admin-demo concede C-310-2026 a soporte-demo.' },
  { id: 'auditoria', label: 'Auditoría', title: 'Pesquisa de auditoría', hint: 'auditor-demo filtra la bitácora.' },
] as const;

type TaskId = (typeof TASKS)[number]['id'];
type Operation = 'RESERVADO' | 'EXCEPCIONAL';

@Component({
  selector: 'unijud-app',
  imports: [ReactiveFormsModule],
  templateUrl: './app.html',
})
export class App implements OnInit {
  private readonly http = inject(HttpClient);
  private deviceKey: CryptoKey | null = null;
  private documentBytes: Uint8Array | null = null;

  protected readonly tasks = TASKS;
  protected readonly actions = [
    ['RESERVED_CONTENT_ACCESS', 'Entrega reservada'],
    ['AUDIT_QUERY_EXECUTED', 'Pesquisa'],
    ['GRANT_CREATED', 'Alta de permiso'],
    ['GRANT_REVOKED', 'Revocación'],
    ['EXCEPTIONAL_ACCESS_GRANTED', 'Alta excepcional'],
    ['SIMULATION_ACCESS', 'Simulación'],
  ] as const;
  protected readonly outcomes = [
    ['RELEASE_AUTHORIZED', 'Entrega autorizada'],
    ['COMPLETED', 'Completado'],
    ['DENIED', 'Denegado'],
    ['UNAVAILABLE', 'No disponible'],
  ] as const;
  protected readonly session = signal<'checking' | 'signedOut' | 'signedIn'>('checking');
  protected readonly task = signal<TaskId>('publica');
  protected readonly current = computed(() => this.tasks.find((item) => item.id === this.task()) ?? this.tasks[0]);
  protected readonly authPending = signal(false);
  protected readonly pending = signal(false);
  protected readonly deviceReady = signal(false);
  protected readonly canSave = signal(false);
  protected readonly pageFull = signal(false);
  protected readonly authMessage = signal('');
  protected readonly message = signal('');
  protected readonly preview = signal('');
  protected readonly result = signal<PublicCase | null>(null);
  protected readonly receipt = signal<Receipt | null>(null);
  protected readonly simulation = signal<SimulationFixture | null>(null);
  protected readonly events = signal<AuditEvent[]>([]);
  protected readonly credentials = new FormGroup({
    username: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(64)] }),
    password: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(256)] }),
  });
  protected readonly rit = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}$/i)],
  });
  protected readonly operation = new FormControl<Operation>('RESERVADO', { nonNullable: true });
  protected readonly beneficiary = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[a-z0-9][a-z0-9-]{0,63}$/)],
  });
  protected readonly minutes = new FormControl(10, {
    nonNullable: true,
    validators: [Validators.required, Validators.min(1), Validators.max(30)],
  });
  protected readonly reason = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.maxLength(200)],
  });
  protected readonly ticket = new FormControl('', { nonNullable: true, validators: [Validators.maxLength(64)] });
  protected readonly revokeId = new FormControl('', { nonNullable: true });
  protected readonly keyMaterial = new FormControl('', { nonNullable: true });
  protected readonly audit = new FormGroup({
    usuario: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(64)] }),
    desde: new FormControl('', { nonNullable: true }),
    hasta: new FormControl('', { nonNullable: true }),
    ip: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(64)] }),
    dispositivo: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(64)] }),
    accion: new FormControl('', { nonNullable: true }),
    resultado: new FormControl('', { nonNullable: true }),
    offset: new FormControl(0, { nonNullable: true, validators: [Validators.min(0), Validators.max(10000)] }),
    limite: new FormControl(25, { nonNullable: true, validators: [Validators.min(1), Validators.max(100)] }),
  });

  ngOnInit(): void {
    this.http.get<void>(SESSION).subscribe({
      next: () => this.session.set('signedIn'),
      error: (error: HttpErrorResponse) => {
        this.session.set('signedOut');
        if (error.status !== 401) this.authMessage.set('La sesión no se pudo comprobar. Intenta iniciar sesión.');
      },
    });
  }

  protected selectTask(id: TaskId): void {
    if (this.pending() || this.authPending()) return;
    this.task.set(id);
    this.clearOutput();
  }

  protected signIn(): void {
    if (this.authPending() || this.session() !== 'signedOut') return;
    if (this.credentials.invalid) {
      this.authMessage.set('Ingresa tu usuario y la clave sintética.');
      return;
    }
    const body = new HttpParams({ fromObject: this.credentials.getRawValue() });
    this.credentials.controls.password.reset();
    this.authMessage.set('');
    this.authPending.set(true);
    this.withCsrf(SESSION, body).subscribe({
      next: () => {
        this.authMessage.set('');
        this.session.set('signedIn');
      },
      error: (error: HttpErrorResponse) => {
        if (error.status === 401) this.authMessage.set('Respuesta 401. El usuario o la clave son incorrectos.');
        else if (error.status === 429) this.authMessage.set('Respuesta 429. Espera un minuto y vuelve a intentarlo.');
        else if (error.status === 403) this.authMessage.set('Respuesta 403. No se pudo validar la sesión.');
        else this.authMessage.set('No se pudo iniciar sesión. Intenta nuevamente.');
      },
    });
  }

  protected signOut(): void {
    if (this.authPending() || this.pending()) return;
    this.authMessage.set('');
    this.authPending.set(true);
    this.withCsrf(`${SESSION}/logout`, null).subscribe({
      next: () => this.clearSession('Respuesta 204. Sesión cerrada.'),
      error: () => this.authMessage.set('No se pudo cerrar la sesión. Intenta nuevamente.'),
    });
  }

  protected searchPublic(): void {
    const rit = this.preparedRit();
    if (!rit) return;
    this.run(
      this.http.get<PublicCase>('/api/v1/causas/publicas', { params: { rit } }),
      (cause) => {
        this.result.set(cause);
        this.done(200, 'Causa pública encontrada.');
      },
      'Esta sesión no puede consultar causas públicas.',
      'No se encontró una causa pública para ese RIT.',
    );
  }

  protected checkReserved(): void {
    const rit = this.preparedRit();
    if (!rit) return;
    this.run(
      this.http.get<{ resultado: string }>('/api/v1/causas/reservadas', { params: { rit } }),
      () => this.done(200, 'Acceso autorizado para esta causa sintética.'),
      'La consulta reservada no está disponible para esta sesión.',
    );
  }

  protected verifyDocument(): void {
    const rit = this.preparedRit();
    if (!rit) return;
    this.run(
      this.http.get('/api/v1/causas/reservadas/contenido/verificacion', {
        params: { rit },
        observe: 'response',
        responseType: 'text',
      }),
      (response) => this.done(response.status, 'El servidor autenticó el documento.'),
      'La verificación no está disponible para esta sesión.',
      'No hay documento para ese RIT.',
    );
  }

  protected download(): void {
    if (!this.canRun()) return;
    const rit = this.preparedRit();
    const key = this.deviceKey;
    if (!rit) return;
    if (!key) {
      this.message.set('Carga la clave privada Ed25519 de esta cuenta.');
      return;
    }
    const operation = this.operation.value;
    const path = operation === 'EXCEPCIONAL'
      ? '/api/v1/simulacion/excepcional/contenido'
      : '/api/v1/causas/reservadas/contenido';
    this.run(
      this.csrfPost<Challenge>('/api/v1/posesion/desafio', null, new HttpParams({ fromObject: { operacion: operation, rit } })).pipe(
        switchMap((challenge) => {
          if (!challenge.mensaje) throw new Error('challenge');
          return from(signUtf8(key, challenge.mensaje)).pipe(
            switchMap((proof) => {
              if (proof.length !== 86) throw new Error('proof');
              return this.http.get(path, {
                params: { rit },
                headers: { 'X-Device-Proof': proof },
                responseType: 'arraybuffer',
                observe: 'response',
              });
            }),
          );
        }),
      ),
      (response) => this.showDocument(response),
      'La entrega fue denegada. Revisa el permiso y la clave.',
      'No hay documento para ese RIT.',
    );
  }

  protected createGrant(): void {
    if (!this.canRun()) return;
    const rit = this.preparedRit();
    if (!rit) return;
    const beneficiary = this.beneficiary.value.trim().toLowerCase();
    const minutes = Number(this.minutes.value);
    const reason = this.reason.value;
    const ticket = this.ticket.value.trim();
    const exceptional = this.task() === 'excepcional';
    if (!/^[a-z0-9][a-z0-9-]{0,63}$/.test(beneficiary) || !Number.isInteger(minutes) || minutes < 1 || minutes > 30 || !this.plainText(reason, 200, true)
      || (ticket.length > 0 && !this.plainText(ticket, 64, true)) || (exceptional && !this.plainText(ticket, 64, true))) {
      this.message.set(exceptional
        ? 'Revisa beneficiario, duración, motivo y ticket.'
        : 'Revisa beneficiario, duración y motivo.');
      return;
    }
    const body: GrantBody = { rit, beneficiario: beneficiary, duracionMinutos: minutes, motivo: reason };
    if (ticket) body.ticket = ticket;
    const path = exceptional ? '/api/v1/simulacion/grants' : '/api/v1/delegaciones';
    this.run(
      this.csrfPost<Receipt>(path, body),
      (receipt) => {
        this.receipt.set(receipt);
        this.revokeId.setValue(receipt.id);
        this.done(201, `Permiso ${receipt.id} hasta ${receipt.expira}.`);
      },
      exceptional ? 'Esta sesión no puede conceder el acceso excepcional.' : 'Esta sesión no puede delegar esa causa.',
    );
  }

  protected revoke(): void {
    if (!this.canRun()) return;
    const id = this.revokeId.value.trim().toLowerCase();
    if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(id)) {
      this.message.set('Ingresa el identificador del permiso.');
      return;
    }
    this.run(
      this.csrfPost<void>(`/api/v1/delegaciones/${id}/revocacion`, null),
      () => {
        this.receipt.set(null);
        this.done(204, 'Revocación confirmada.');
      },
      'Esta sesión no puede revocar ese permiso.',
    );
  }

  protected loadSimulation(): void {
    if (!this.canRun()) return;
    this.run(
      this.http.get<SimulationFixture>('/api/v1/simulacion'),
      (sample) => {
        this.simulation.set(sample);
        this.done(200, 'Ejemplo sintético disponible.');
      },
      'La simulación no está disponible para esta sesión.',
    );
  }

  protected searchAudit(): void {
    if (!this.canRun()) return;
    const params = this.auditParams();
    if (!params) return;
    this.run(
      this.http.get<AuditEvent[]>('/api/v1/auditoria/eventos', { params }),
      (events) => {
        this.events.set(events);
        this.pageFull.set(events.length === Number(this.audit.controls.limite.value));
        const count = events.length === 1 ? '1 evento' : `${events.length} eventos`;
        this.done(200, events.length === 0 ? 'No hay eventos para ese filtro.' : `${count}.`);
      },
      'Esta sesión no puede pesquisar la auditoría.',
    );
  }

  protected stepAudit(direction: -1 | 1): void {
    const limit = Number(this.audit.controls.limite.value);
    const offset = Number(this.audit.controls.offset.value);
    const step = Number.isInteger(limit) && limit > 0 ? limit : 25;
    const next = offset + direction * step;
    if (!Number.isInteger(offset) || next < 0 || next > 10000) return;
    this.audit.controls.offset.setValue(next);
    this.searchAudit();
  }

  protected async loadPastedKey(): Promise<void> {
    const value = this.keyMaterial.value;
    this.keyMaterial.reset();
    if (!value.trim()) {
      this.message.set('Ingresa la clave privada en PKCS#8.');
      return;
    }
    await this.adoptKey(importEd25519(value));
  }

  protected async loadKeyFile(event: Event): Promise<void> {
    const input = event.target;
    if (!(input instanceof HTMLInputElement)) return;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    if (file.size > 8192) {
      this.message.set('El archivo de la clave supera el tamaño permitido.');
      return;
    }
    const bytes = new Uint8Array(await file.arrayBuffer());
    const pem = bytes[0] !== 0x30;
    await this.adoptKey(pem ? importEd25519(new TextDecoder().decode(bytes)) : importEd25519Bytes(bytes));
  }

  protected saveDocument(): void {
    const bytes = this.documentBytes;
    if (!bytes || bytes.byteLength === 0) return;
    const copy = new ArrayBuffer(bytes.byteLength);
    new Uint8Array(copy).set(bytes);
    const url = URL.createObjectURL(new Blob([copy], { type: 'application/octet-stream' }));
    const anchor = document.createElement('a');
    anchor.href = url;
    anchor.download = 'documento-sintetico.txt';
    anchor.rel = 'noopener';
    document.body.append(anchor);
    anchor.click();
    anchor.remove();
    URL.revokeObjectURL(url);
  }

  private async adoptKey(pending: Promise<CryptoKey>): Promise<void> {
    try {
      this.deviceKey = await pending;
      this.deviceReady.set(true);
      this.message.set('Clave lista en memoria.');
    } catch {
      this.message.set('No se pudo usar esa clave privada.');
    }
  }

  private showDocument(response: HttpResponse<ArrayBuffer>): void {
    const copy = new Uint8Array(response.body?.byteLength ?? 0);
    if (response.body) copy.set(new Uint8Array(response.body));
    this.documentBytes = copy;
    this.canSave.set(copy.byteLength > 0);
    let preview = '';
    try {
      const text = new TextDecoder('utf-8', { fatal: true }).decode(copy);
      preview = text.length > 4000 ? `${text.slice(0, 4000)}…` : text;
    } catch {
      preview = '';
    }
    this.preview.set(preview);
    this.done(response.status, `Documento recibido, ${copy.byteLength} bytes.`);
  }

  private auditParams(): HttpParams | null {
    if (this.audit.invalid) {
      this.message.set('Revisa los filtros de la pesquisa.');
      return null;
    }
    const raw = this.audit.getRawValue();
    const desde = this.instant(raw.desde);
    const hasta = this.instant(raw.hasta);
    if ((raw.desde && !desde) || (raw.hasta && !hasta)) {
      this.message.set('Ingresa un intervalo de fechas válido.');
      return null;
    }
    if (desde && hasta && desde >= hasta) {
      this.message.set('La fecha inicial debe ser anterior a la final.');
      return null;
    }
    const offset = Number(raw.offset);
    const limite = Number(raw.limite);
    if (!Number.isInteger(offset) || offset < 0 || offset > 10000 || !Number.isInteger(limite) || limite < 1 || limite > 100) {
      this.message.set('Revisa el límite y el desplazamiento.');
      return null;
    }
    let params = new HttpParams().set('offset', String(offset)).set('limite', String(limite));
    const add = (name: string, value: string) => {
      const trimmed = value.trim();
      if (trimmed) params = params.set(name, trimmed);
    };
    add('usuario', raw.usuario);
    add('ip', raw.ip);
    add('dispositivo', raw.dispositivo);
    add('accion', raw.accion);
    add('resultado', raw.resultado);
    if (desde) params = params.set('desde', desde);
    if (hasta) params = params.set('hasta', hasta);
    return params;
  }

  private instant(value: string): string | null {
    if (!value.trim()) return null;
    const parsed = new Date(value);
    return Number.isNaN(parsed.getTime()) ? null : parsed.toISOString();
  }

  private plainText(value: string, max: number, required: boolean): boolean {
    if (!required && value.length === 0) return true;
    return value.length > 0 && value.length <= max && !/[\u0000-\u001F\u007F]/.test(value) && value.trim().length > 0;
  }

  private preparedRit(): string | null {
    if (!this.canRun()) return null;
    this.rit.setValue(this.rit.value.trim());
    if (this.rit.invalid) {
      this.message.set('Ingresa un RIT con el formato C-100-2026.');
      return null;
    }
    return this.rit.value;
  }

  private canRun(): boolean {
    return !this.pending() && !this.authPending() && this.session() === 'signedIn';
  }

  private run<T>(source: Observable<T>, onOk: (value: T) => void, denied: string, missing = 'No hay un recurso para ese dato.'): void {
    if (!this.canRun()) return;
    this.pending.set(true);
    this.clearOutput();
    source.pipe(finalize(() => this.pending.set(false))).subscribe({
      next: onOk,
      error: (error: unknown) => {
        if (error instanceof HttpErrorResponse) this.fail(error, denied, missing);
        else this.message.set('No se pudo firmar el desafío.');
      },
    });
  }

  private csrfPost<T>(path: string, body: HttpParams | GrantBody | null, params?: HttpParams) {
    return this.http.get<CsrfToken>('/api/v1/csrf').pipe(
      switchMap(({ headerName, token }) => this.http.post<T>(path, body, {
        headers: { [headerName]: token },
        params,
      })),
    );
  }

  private withCsrf(path: string, body: HttpParams | null) {
    return this.csrfPost<void>(path, body).pipe(finalize(() => this.authPending.set(false)));
  }

  private done(status: number, text: string): void {
    this.message.set(`Respuesta ${status}. ${text}`);
  }

  private fail(error: HttpErrorResponse, denied: string, missing: string): void {
    if (error.status === 401) {
      this.clearSession('Respuesta 401. La sesión finalizó. Inicia sesión para continuar.');
      return;
    }
    const detail = error.status === 403 ? denied
      : error.status === 404 ? missing
        : error.status === 400 ? 'Revisa el formato de los datos.'
          : error.status === 429 ? 'Espera un minuto y vuelve a intentarlo.'
            : error.status === 503 ? 'La operación no está disponible.'
              : 'No se pudo completar.';
    this.done(error.status, detail);
  }

  private clearOutput(): void {
    this.message.set('');
    this.result.set(null);
    this.simulation.set(null);
    this.events.set([]);
    this.preview.set('');
    this.canSave.set(false);
    this.pageFull.set(false);
    this.documentBytes = null;
  }

  private clearSession(message: string): void {
    this.deviceKey = null;
    this.deviceReady.set(false);
    this.keyMaterial.reset();
    this.task.set('publica');
    this.rit.reset();
    this.operation.setValue('RESERVADO');
    this.beneficiary.reset();
    this.minutes.setValue(10);
    this.reason.reset();
    this.ticket.reset();
    this.revokeId.reset();
    this.receipt.set(null);
    this.audit.reset({
      usuario: '', desde: '', hasta: '', ip: '', dispositivo: '', accion: '', resultado: '', offset: 0, limite: 25,
    });
    this.clearOutput();
    this.authMessage.set(message);
    this.session.set('signedOut');
  }
}
