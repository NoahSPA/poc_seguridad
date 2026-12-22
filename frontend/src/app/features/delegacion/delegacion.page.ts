import { Component, inject } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { ModeloCliente } from '../../core/modelo.client';

@Component({
  selector: 'delegacion-page',
  imports: [ReactiveFormsModule],
  templateUrl: './delegacion.page.html',
})
export class DelegacionPage {
  private readonly modelo = inject(ModeloCliente);
  protected readonly activity = inject(Activity);
  protected readonly rit = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}$/i)],
  });
  protected readonly beneficiary = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[a-z0-9][a-z0-9-]{0,63}$/)],
  });
  protected readonly minutes = new FormControl(30, {
    nonNullable: true,
    validators: [Validators.required, Validators.min(1), Validators.max(1440)],
  });
  protected readonly reason = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.maxLength(200)],
  });

  /**
   * Propósito: otorgar un acceso temporal del modelo.
   * Detalle: valida beneficiario, minutos y motivo, y envía la autorización.
   * Observación: no incluye ticket ni permite aprobarse a sí mismo.
   */
  protected create(): void {
    if (!this.activity.canRun()) return;
    this.rit.setValue(this.rit.value.trim());
    const beneficiary = this.beneficiary.value.trim().toLowerCase();
    const minutes = Number(this.minutes.value);
    const reason = this.reason.value.trim();
    if (this.rit.invalid || !/^[a-z0-9][a-z0-9-]{0,63}$/.test(beneficiary)
      || !Number.isInteger(minutes) || minutes < 1 || minutes > 1440 || !plainText(reason, 200, true)) {
      this.activity.message.set('Revisa RIT, beneficiario, minutos y motivo.');
      return;
    }
    this.activity.run(
      this.modelo.autorizar(this.rit.value, beneficiary, minutes, reason),
      () => this.activity.done(204, 'Acceso otorgado.'),
      'Esta sesión no puede autorizar ese acceso.',
    );
  }
}

/**
 * Propósito: aceptar solo texto plano acotado para el motivo u otro campo libre.
 * Detalle: permite vacío si no es obligatorio y rechaza controles, exceso de largo o solo espacios.
 * Observación: no sanea HTML; solo decide si el valor es aceptable.
 */
export function plainText(value: string, max: number, required: boolean): boolean {
  if (!required && value.length === 0) return true;
  return value.length > 0 && value.length <= max && !/[\u0000-\u001F\u007F]/.test(value) && value.trim().length > 0;
}
