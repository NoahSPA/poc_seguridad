import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../../core/activity';
import { CausaModelo } from '../../../core/models';
import { ModeloCliente } from '../../../core/modelo.client';

@Component({
  selector: 'causa-reservada-page',
  imports: [ReactiveFormsModule],
  templateUrl: './reservada.page.html',
})
export class ReservadaPage {
  private readonly modelo = inject(ModeloCliente);
  protected readonly activity = inject(Activity);
  protected readonly result = signal<CausaModelo | null>(null);
  protected readonly rit = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}$/i)],
  });
  protected readonly estado = new FormControl('EN_TRAMITE', { nonNullable: true });

  /**
   * Propósito: modificar el estado de una causa.
   * Detalle: envía el RIT y EN_TRAMITE o TERMINADA.
   * Observación: no envía carátula ni antecedentes.
   */
  protected save(): void {
    const rit = this.prepared();
    if (!rit) return;
    const estado = this.estado.value;
    if (estado !== 'EN_TRAMITE' && estado !== 'TERMINADA') {
      this.activity.message.set('Elige un estado de la lista.');
      return;
    }
    this.activity.run(
      this.modelo.modificarCausa(rit, estado),
      (cause) => {
        this.result.set(cause);
        this.activity.done(200, 'Causa modificada.');
      },
      'Esta sesión no puede modificar la causa.',
      'No hay una causa para ese RIT.',
      () => this.result.set(null),
    );
  }

  /**
   * Propósito: obtener un RIT usable antes de modificar la causa.
   * Detalle: exige sesión, recorta el valor y valida el formato.
   * Observación: un RIT inválido deja el aviso y no envía el cambio.
   */
  private prepared(): string | null {
    if (!this.activity.canRun()) return null;
    this.rit.setValue(this.rit.value.trim());
    if (this.rit.invalid) {
      this.activity.message.set('Ingresa un RIT con el formato C-100-2026.');
      return null;
    }
    return this.rit.value;
  }
}
