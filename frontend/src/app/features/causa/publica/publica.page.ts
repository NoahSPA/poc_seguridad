import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../../core/activity';
import { PublicCase } from '../../../core/models';
import { CausaPublicaUseCase } from './causa-publica.use-case';

@Component({
  selector: 'causa-publica-page',
  imports: [ReactiveFormsModule],
  templateUrl: './publica.page.html',
})
export class PublicaPage {
  private readonly publica = inject(CausaPublicaUseCase);
  protected readonly activity = inject(Activity);
  protected readonly rit = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}$/i)],
  });
  protected readonly result = signal<PublicCase | null>(null);

  /**
   * Propósito: consultar una causa del modelo desde esta pantalla.
   * Detalle: valida el RIT y muestra tribunal, estado y clasificación.
   * Observación: no pide ni muestra la carátula.
   */
  protected search(): void {
    const rit = this.prepared();
    if (!rit) return;
    this.publica.search(rit,
      (cause) => {
        this.result.set(cause);
      },
      () => this.result.set(null));
  }

  /**
   * Propósito: obtener un RIT usable antes de consultar la causa.
   * Detalle: exige sesión, recorta el valor y valida el formato.
   * Observación: un RIT inválido deja el aviso y no consulta.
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
