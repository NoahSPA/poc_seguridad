import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Activity } from '../../core/activity';
import { AuditEvent } from '../../core/models';

@Injectable({ providedIn: 'root' })
export class AuditoriaUseCase {
  private readonly http = inject(HttpClient);
  private readonly activity = inject(Activity);

  /**
   * Propósito: consultar la bitácora con los filtros ya validados.
   * Detalle: pide los eventos, los muestra y resume el conteo o el vacío.
   * Observación: un 403 deja el aviso de sesión sin permiso de pesquisa.
   */
  search(params: HttpParams, show: (events: AuditEvent[]) => void, clear: () => void): void {
    this.activity.run(
      this.http.get<AuditEvent[]>('/api/v1/auditoria/eventos', { params }),
      (events) => {
        show(events);
        const count = events.length === 1 ? '1 evento' : `${events.length} eventos`;
        this.activity.done(200, events.length === 0 ? 'No hay eventos para ese filtro.' : `${count}.`);
      },
      'Esta sesión no puede pesquisar la auditoría.',
      'No hay un recurso para ese dato.',
      clear,
    );
  }
}
