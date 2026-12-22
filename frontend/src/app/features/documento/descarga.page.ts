import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { DocumentoModelo } from '../../core/models';
import { ModeloCliente } from '../../core/modelo.client';

@Component({
  selector: 'documento-descarga-page',
  imports: [ReactiveFormsModule],
  templateUrl: './descarga.page.html',
})
export class DescargaPage {
  private readonly modelo = inject(ModeloCliente);
  protected readonly activity = inject(Activity);
  protected readonly documents = signal<DocumentoModelo[]>([]);
  protected readonly selectedFile = signal<File | null>(null);
  protected readonly rit = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}$/i)],
  });

  /**
   * Propósito: listar los documentos de una causa sin abrirlos.
   * Detalle: consulta por RIT y muestra identificador, versión y clasificación.
   * Observación: el contenido no viene en esta lista.
   */
  protected list(): void {
    const rit = this.prepared();
    if (!rit) return;
    this.activity.run(
      this.modelo.listarDocumentos(rit),
      (rows) => {
        this.documents.set(rows);
        this.activity.done(200, rows.length === 0 ? 'La causa no tiene documentos.' : 'Documentos listados.');
      },
      'Esta sesión no puede listar documentos.',
      'No hay una causa para ese RIT.',
      () => this.documents.set([]),
    );
  }

  /**
   * Propósito: recordar el PDF elegido para incorporarlo después.
   * Detalle: lee el primer archivo del control o deja la selección vacía.
   * Observación: no envía el archivo en este paso.
   */
  protected chooseFile(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.selectedFile.set(input.files?.[0] ?? null);
  }

  /**
   * Propósito: incorporar el PDF seleccionado a la causa.
   * Detalle: exige RIT y archivo, envía la carga y anuncia el alta cifrada.
   * Observación: sin archivo o RIT válido no llama al servidor.
   */
  protected upload(): void {
    const rit = this.prepared();
    const archivo = this.selectedFile();
    if (!rit || !archivo) {
      this.activity.message.set('Selecciona un PDF y un RIT válido.');
      return;
    }
    this.activity.run(this.modelo.crearArchivo(rit, archivo),
      () => this.activity.done(201, 'PDF cifrado incorporado.'),
      'Esta sesión no puede incorporar documentos.',
      'No hay una causa para ese RIT.');
  }

  /**
   * Propósito: obtener un RIT usable antes de listar o incorporar documentos.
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
