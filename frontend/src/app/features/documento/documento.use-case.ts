import { HttpClient, HttpParams, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { from, switchMap } from 'rxjs';
import { Activity } from '../../core/activity';
import { Challenge } from '../../core/models';
import { signUtf8 } from '../../core/possession';

@Injectable({ providedIn: 'root' })
export class DocumentoUseCase {
  private readonly http = inject(HttpClient);
  private readonly activity = inject(Activity);

  /**
   * Propósito: pedir al servidor que autentique el documento reservado histórico.
   * Detalle: consulta la verificación por RIT y anuncia el resultado con el código HTTP.
   * Observación: no descarga el contenido.
   */
  verify(rit: string): void {
    this.activity.run(
      this.http.get('/api/v1/causas/reservadas/contenido/verificacion', {
        params: { rit },
        observe: 'response',
        responseType: 'text',
      }),
      (response) => this.activity.done(response.status, 'El servidor autenticó el documento.'),
      'La verificación no está disponible para esta sesión.',
      'No hay documento para ese RIT.',
    );
  }

  /**
   * Propósito: descargar contenido reservado o excepcional tras probar posesión de la clave.
   * Detalle: pide un desafío, lo firma, exige una prueba de largo fijo y obtiene el binario con la cabecera de prueba.
   * Observación: un desafío vacío o una firma de largo distinto aborta sin entregar el archivo.
   */
  download(rit: string, operation: 'RESERVADO' | 'EXCEPCIONAL', key: CryptoKey, show: (response: HttpResponse<ArrayBuffer>) => void, clear: () => void): void {
    const path = operation === 'EXCEPCIONAL'
      ? '/api/v1/simulacion/excepcional/contenido'
      : '/api/v1/causas/reservadas/contenido';
    this.activity.run(
      this.activity.csrfPost<Challenge>('/api/v1/posesion/desafio', null, new HttpParams({ fromObject: { operacion: operation, rit } })).pipe(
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
      (response) => show(response),
      'La entrega fue denegada. Revisa el permiso y la clave.',
      'No hay documento para ese RIT.',
      clear,
    );
  }
}
