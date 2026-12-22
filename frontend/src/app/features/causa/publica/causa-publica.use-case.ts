import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Activity } from '../../../core/activity';
import { PublicCase, PublicCaseBody } from '../../../core/models';

@Injectable({ providedIn: 'root' })
export class CausaPublicaUseCase {
  private readonly http = inject(HttpClient);
  private readonly activity = inject(Activity);

  /**
   * Propósito: consultar una causa pública por RIT en la API histórica.
   * Detalle: pide la proyección, la muestra y anuncia el hallazgo.
   * Observación: no pide ni muestra la carátula.
   */
  search(rit: string, show: (cause: PublicCase) => void, clear: () => void): void {
    this.activity.run(
      this.http.get<PublicCase>('/api/v1/causas/publicas', { params: { rit } }),
      (cause) => {
        show(cause);
        this.activity.done(200, 'Causa pública encontrada.');
      },
      'Esta sesión no puede consultar causas públicas.',
      'No se encontró una causa pública para ese RIT.',
      clear,
    );
  }

  /**
   * Propósito: registrar una causa pública en la API histórica.
   * Detalle: envía el cuerpo con CSRF, muestra la causa creada y anuncia el alta.
   * Observación: el tribunal lo resuelve el servidor.
   */
  create(body: PublicCaseBody, show: (cause: PublicCase) => void, clear: () => void): void {
    this.activity.run(
      this.activity.csrfPost<PublicCase>('/api/v1/causas/publicas', body),
      (cause) => {
        show(cause);
        this.activity.done(201, 'Causa pública registrada.');
      },
      'Esta sesión no puede crear causas públicas.',
      'No hay un recurso para ese dato.',
      clear,
    );
  }
}
