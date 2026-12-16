import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { ModeloCliente } from '../../core/modelo.client';

@Component({
  selector: 'documento-contenido-page',
  imports: [ReactiveFormsModule],
  templateUrl: './documento-contenido.page.html',
})
export class DocumentoContenidoPage {
  private readonly modelo = inject(ModeloCliente);
  protected readonly activity = inject(Activity);
  protected readonly contenido = signal('');
  protected readonly id = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[0-9a-f]{32}$/)],
  });

  /**
   * Propósito: descargar el contenido autorizado de un documento.
   * Detalle: pide el identificador de 32 hexadecimales y muestra el texto.
   * Observación: no ofrece exportación. Quien no tiene el permiso recibe denegación.
   */
  protected download(): void {
    if (!this.activity.canRun()) return;
    const id = this.id.value.trim().toLowerCase();
    this.id.setValue(id);
    if (this.id.invalid) {
      this.activity.message.set('Ingresa el identificador del documento.');
      return;
    }
    this.activity.run(
      this.modelo.descargar(id),
      (body) => {
        this.contenido.set(body.contenido);
        this.activity.done(200, 'Documento descargado.');
      },
      'Esta sesión no puede descargar el documento.',
      'No hay un documento para ese identificador.',
      () => this.contenido.set(''),
    );
  }
}
