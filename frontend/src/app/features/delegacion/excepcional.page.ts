import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { ReglaModelo } from '../../core/models';
import { ModeloCliente } from '../../core/modelo.client';

@Component({
  selector: 'delegacion-excepcional-page',
  imports: [ReactiveFormsModule],
  templateUrl: './excepcional.page.html',
})
export class ExcepcionalPage {
  private readonly modelo = inject(ModeloCliente);
  protected readonly activity = inject(Activity);
  protected readonly reglas = signal<ReglaModelo[]>([]);
  protected readonly rit = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}$/i)],
  });

  /**
   * Propósito: consultar las reglas de una causa.
   * Detalle: pide el listado por RIT y muestra efecto y beneficiario.
   * Observación: el motivo no viene en la respuesta.
   */
  protected load(): void {
    if (!this.activity.canRun()) return;
    this.rit.setValue(this.rit.value.trim());
    if (this.rit.invalid) {
      this.activity.message.set('Ingresa un RIT con el formato C-100-2026.');
      return;
    }
    this.activity.run(
      this.modelo.reglas(this.rit.value),
      (rows) => {
        this.reglas.set(rows);
        this.activity.done(200, rows.length === 0 ? 'La causa no tiene reglas.' : 'Reglas consultadas.');
      },
      'Esta sesión no puede consultar las reglas.',
      'No hay una causa para ese RIT.',
      () => this.reglas.set([]),
    );
  }
}
