import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { ModeloCliente } from '../../core/modelo.client';

@Component({
  selector: 'delegacion-simulacion-page',
  imports: [ReactiveFormsModule],
  templateUrl: './simulacion.page.html',
})
export class SimulacionPage {
  private readonly modelo = inject(ModeloCliente);
  protected readonly activity = inject(Activity);
  protected readonly efecto = signal('');
  protected readonly rit = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}$/i)],
  });
  protected readonly beneficiary = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[a-z0-9][a-z0-9-]{0,63}$/)],
  });

  /**
   * Propósito: simular el acceso de otra cuenta sin concederlo.
   * Detalle: consulta el efecto para el RIT y el beneficiario.
   * Observación: no crea una autorización.
   */
  protected load(): void {
    if (!this.activity.canRun()) return;
    this.rit.setValue(this.rit.value.trim());
    const beneficiary = this.beneficiary.value.trim().toLowerCase();
    if (this.rit.invalid || !/^[a-z0-9][a-z0-9-]{0,63}$/.test(beneficiary)) {
      this.activity.message.set('Revisa el RIT y el beneficiario.');
      return;
    }
    this.activity.run(
      this.modelo.simular(this.rit.value, beneficiary),
      (body) => {
        this.efecto.set(body.efecto);
        this.activity.done(200, `Efecto ${body.efecto}.`);
      },
      'Esta sesión no puede simular el acceso.',
      'No hay una causa para ese RIT.',
      () => this.efecto.set(''),
    );
  }
}
