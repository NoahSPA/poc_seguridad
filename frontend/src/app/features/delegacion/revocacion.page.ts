import { Component, inject } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { ModeloCliente } from '../../core/modelo.client';

@Component({
  selector: 'delegacion-revocacion-page',
  imports: [ReactiveFormsModule],
  templateUrl: './revocacion.page.html',
})
export class RevocacionPage {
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

  /**
   * Propósito: revocar el acceso de un beneficiario sobre una causa.
   * Detalle: envía el RIT y la cuenta al cierre de autorización.
   * Observación: no borra la causa ni la reserva.
   */
  protected revoke(): void {
    if (!this.activity.canRun()) return;
    this.rit.setValue(this.rit.value.trim());
    const beneficiary = this.beneficiary.value.trim().toLowerCase();
    if (this.rit.invalid || !/^[a-z0-9][a-z0-9-]{0,63}$/.test(beneficiary)) {
      this.activity.message.set('Revisa el RIT y el beneficiario.');
      return;
    }
    this.activity.run(
      this.modelo.revocar(this.rit.value, beneficiary),
      () => this.activity.done(204, 'Acceso revocado.'),
      'Esta sesión no puede revocar ese acceso.',
    );
  }
}
