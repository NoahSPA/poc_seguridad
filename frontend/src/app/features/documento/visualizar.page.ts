import { Component, inject, signal } from '@angular/core';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { ModeloCliente } from '../../core/modelo.client';

@Component({
  selector: 'documento-visualizar-page',
  imports: [ReactiveFormsModule],
  templateUrl: './visualizar.page.html',
})
export class VisualizarPage {
  private readonly modelo = inject(ModeloCliente);
  private readonly sanitizer = inject(DomSanitizer);
  protected readonly activity = inject(Activity);
  protected readonly pdfUrl = signal<SafeResourceUrl | null>(null);
  protected readonly id = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^(?:[0-9a-f]{32}|[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})$/i)],
  });

  /**
   * Propósito: mostrar el PDF autorizado dentro del visor del navegador.
   * Detalle: valida el identificador, pide la visualización, arma un blob y lo asigna a la URL segura.
   * Observación: no ofrece descarga; un fallo limpia la URL previa.
   */
  protected view(): void {
    if (!this.activity.canRun()) {
      this.activity.message.set(
        this.activity.session() === 'signedIn'
          ? 'Espera a que termine la operación anterior.'
          : 'La sesión no está activa. Inicia sesión nuevamente y vuelve a intentar.'
      );
      return;
    }
    const compact = this.id.value.trim().toLowerCase().replaceAll('-', '');
    const id = compact.length === 32
      ? `${compact.slice(0, 8)}-${compact.slice(8, 12)}-${compact.slice(12, 16)}-${compact.slice(16, 20)}-${compact.slice(20)}`
      : compact;
    this.id.setValue(id);
    if (this.id.invalid) {
      this.activity.message.set('Ingresa el identificador del documento.');
      return;
    }
    this.activity.run(this.modelo.visualizar(id), (body) => {
      const binary = Uint8Array.from(atob(body.contenidoBase64), (char) => char.charCodeAt(0));
      const url = URL.createObjectURL(new Blob([binary], { type: 'application/pdf' }));
      this.pdfUrl.set(this.sanitizer.bypassSecurityTrustResourceUrl(url));
      this.activity.done(200, 'PDF visualizado dentro del navegador.');
    }, 'Esta sesión no puede visualizar el documento.', 'No hay un documento para ese identificador.',
      () => this.pdfUrl.set(null));
  }
}
