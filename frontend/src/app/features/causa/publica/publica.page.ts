import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../../core/activity';
import { CausaModelo } from '../../../core/models';
import { ModeloCliente } from '../../../core/modelo.client';

@Component({
  selector: 'causa-publica-page',
  imports: [ReactiveFormsModule],
  templateUrl: './publica.page.html',
})
export class PublicaPage {
  private readonly modelo = inject(ModeloCliente);
  protected readonly activity = inject(Activity);
  protected readonly rit = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}$/i)],
  });
  protected readonly result = signal<CausaModelo | null>(null);

  /**
   * Propósito: consultar una causa del modelo desde esta pantalla.
   * Detalle: valida el RIT y muestra tribunal, estado y clasificación.
   * Observación: no pide ni muestra la carátula.
   */
  protected search(): void {
    const rit = this.prepared();
    if (!rit) return;
    this.activity.run(
      this.modelo.consultar(rit),
      (cause) => {
        this.result.set(cause);
        this.activity.done(200, 'Causa encontrada.');
      },
      'Esta sesión no puede consultar esa causa.',
      'No hay una causa para ese RIT.',
      () => this.result.set(null),
    );
  }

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
