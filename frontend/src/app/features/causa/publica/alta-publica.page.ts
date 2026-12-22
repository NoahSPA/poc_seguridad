import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../../core/activity';
import { CausaModelo } from '../../../core/models';
import { ModeloCliente } from '../../../core/modelo.client';

@Component({
  selector: 'causa-alta-publica-page',
  imports: [ReactiveFormsModule],
  templateUrl: './alta-publica.page.html',
})
export class AltaPublicaPage {
  private readonly modelo = inject(ModeloCliente);
  protected readonly activity = inject(Activity);
  protected readonly rit = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}$/i)],
  });
  protected readonly caratula = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.maxLength(200)],
  });
  protected readonly clasificacion = new FormControl<'PUBLICA' | 'RESERVADO'>('PUBLICA', { nonNullable: true });
  protected readonly result = signal<CausaModelo | null>(null);

  /**
   * Propósito: crear una causa con el permiso CAUSA_CREAR.
   * Detalle: envía RIT y carátula y muestra los metadatos que devuelve el servidor.
   * Observación: el tribunal se resuelve en servidor y la clasificación se limita al catálogo permitido.
   */
  protected create(): void {
    const rit = this.prepared();
    if (!rit) return;
    const caratula = this.caratula.value.trim();
    if (caratula.length === 0 || caratula.length > 200) {
      this.activity.message.set('Ingresa la carátula.');
      return;
    }
    this.activity.run(
      this.modelo.crear(rit, caratula, this.clasificacion.value),
      (cause) => {
        this.result.set(cause);
        this.activity.done(201, 'Causa creada.');
      },
      'Esta sesión no puede crear causas.',
      'No hay un recurso para ese dato.',
      () => this.result.set(null),
    );
  }

  /**
   * Propósito: obtener un RIT usable antes de crear la causa.
   * Detalle: exige sesión, recorta el valor y valida el formato.
   * Observación: un RIT inválido deja el aviso y no envía el alta.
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
