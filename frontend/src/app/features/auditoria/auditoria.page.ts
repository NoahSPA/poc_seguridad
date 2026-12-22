import { HttpParams } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { AuditEvent } from '../../core/models';
import { AuditoriaUseCase } from './auditoria.use-case';

@Component({
  selector: 'auditoria-page',
  imports: [ReactiveFormsModule],
  templateUrl: './auditoria.page.html',
})
export class AuditoriaPage {
  private readonly useCase = inject(AuditoriaUseCase);
  protected readonly activity = inject(Activity);
  protected readonly events = signal<AuditEvent[]>([]);
  protected readonly pageFull = signal(false);
  protected readonly actions = [
    ['RESERVED_CONTENT_ACCESS', 'Entrega reservada'],
    ['AUDIT_QUERY_EXECUTED', 'Pesquisa'],
    ['GRANT_CREATED', 'Alta de permiso'],
    ['GRANT_REVOKED', 'Revocación'],
    ['EXCEPTIONAL_ACCESS_GRANTED', 'Alta excepcional'],
    ['SIMULATION_ACCESS', 'Simulación'],
    ['PUBLIC_CASE_CREATED', 'Alta pública'],
    ['RESERVED_CASE_CREATED', 'Alta reservada'],
  ] as const;
  protected readonly outcomes = [
    ['RELEASE_AUTHORIZED', 'Entrega autorizada'],
    ['COMPLETED', 'Completado'],
    ['DENIED', 'Denegado'],
    ['UNAVAILABLE', 'No disponible'],
  ] as const;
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

  /**
   * Propósito: lanzar la pesquisa con los filtros de la pantalla.
   * Detalle: exige sesión, arma los parámetros y muestra los eventos o limpia la lista.
   * Observación: un filtro inválido no llama al servidor.
   */
  protected search(): void {
    if (!this.activity.canRun()) return;
    const params = this.params();
    if (!params) return;
    const limit = Number(this.audit.controls.limite.value);
    this.useCase.search(params, (events) => {
      this.events.set(events);
      this.pageFull.set(events.length === limit);
    }, () => {
      this.events.set([]);
      this.pageFull.set(false);
    });
  }

  /**
   * Propósito: avanzar o retroceder la página de la pesquisa.
   * Detalle: calcula el siguiente desplazamiento con el límite vigente y, si cabe, vuelve a buscar.
   * Observación: no sale del rango 0 a 10000.
   */
  protected step(direction: -1 | 1): void {
    const limit = Number(this.audit.controls.limite.value);
    const offset = Number(this.audit.controls.offset.value);
    const step = Number.isInteger(limit) && limit > 0 ? limit : 25;
    const next = offset + direction * step;
    if (!Number.isInteger(offset) || next < 0 || next > 10000) return;
    this.audit.controls.offset.setValue(next);
    this.search();
  }

  /**
   * Propósito: traducir el formulario a parámetros de consulta válidos.
   * Detalle: valida fechas, orden del intervalo, límite y desplazamiento, y añade solo filtros con texto.
   * Observación: si algo falla, deja el aviso y no devuelve parámetros.
   */
  private params(): HttpParams | null {
    if (this.audit.invalid) {
      this.activity.message.set('Revisa los filtros de la pesquisa.');
      return null;
    }
    const raw = this.audit.getRawValue();
    const desde = instant(raw.desde);
    const hasta = instant(raw.hasta);
    if ((raw.desde && !desde) || (raw.hasta && !hasta)) {
      this.activity.message.set('Ingresa un intervalo de fechas válido.');
      return null;
    }
    if (desde && hasta && desde >= hasta) {
      this.activity.message.set('La fecha inicial debe ser anterior a la final.');
      return null;
    }
    const offset = Number(raw.offset);
    const limite = Number(raw.limite);
    if (!Number.isInteger(offset) || offset < 0 || offset > 10000 || !Number.isInteger(limite) || limite < 1 || limite > 100) {
      this.activity.message.set('Revisa el límite y el desplazamiento.');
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
}

/**
 * Propósito: convertir una fecha del formulario a instante ISO.
 * Detalle: trata el vacío como ausencia y una fecha inválida como nulo.
 * Observación: no aplica zona horaria propia; usa la del navegador al interpretar el valor.
 */
function instant(value: string): string | null {
  if (!value.trim()) return null;
  const parsed = new Date(value);
  return Number.isNaN(parsed.getTime()) ? null : parsed.toISOString();
}
