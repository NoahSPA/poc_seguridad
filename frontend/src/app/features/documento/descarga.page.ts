import { HttpResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Activity } from '../../core/activity';
import { importEd25519, importEd25519Bytes } from '../../core/possession';
import { DocumentoUseCase } from './documento.use-case';

type Operation = 'RESERVADO' | 'EXCEPCIONAL';

@Component({
  selector: 'documento-descarga-page',
  imports: [ReactiveFormsModule],
  templateUrl: './descarga.page.html',
})
export class DescargaPage {
  private readonly useCase = inject(DocumentoUseCase);
  private deviceKey: CryptoKey | null = null;
  private documentBytes: Uint8Array | null = null;
  protected readonly activity = inject(Activity);
  protected readonly deviceReady = signal(false);
  protected readonly canSave = signal(false);
  protected readonly preview = signal('');
  protected readonly rit = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^[A-Z]-[1-9][0-9]{0,8}-[0-9]{4}$/i)],
  });
  protected readonly operation = new FormControl<Operation>('RESERVADO', { nonNullable: true });
  protected readonly keyMaterial = new FormControl('', { nonNullable: true });

  protected async loadPastedKey(): Promise<void> {
    const value = this.keyMaterial.value;
    this.keyMaterial.reset();
    if (!value.trim()) {
      this.activity.message.set('Ingresa la clave privada en PKCS#8.');
      return;
    }
    await this.adoptKey(importEd25519(value));
  }

  protected async loadKeyFile(event: Event): Promise<void> {
    const input = event.target;
    if (!(input instanceof HTMLInputElement)) return;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    if (file.size > 8192) {
      this.activity.message.set('El archivo de la clave supera el tamaño permitido.');
      return;
    }
    const bytes = new Uint8Array(await file.arrayBuffer());
    const pem = bytes[0] !== 0x30;
    await this.adoptKey(pem ? importEd25519(new TextDecoder().decode(bytes)) : importEd25519Bytes(bytes));
  }

  protected download(): void {
    if (!this.activity.canRun()) return;
    const rit = this.prepared();
    const key = this.deviceKey;
    if (!rit) return;
    if (!key) {
      this.activity.message.set('Carga la clave privada Ed25519 de esta cuenta.');
      return;
    }
    this.useCase.download(rit, this.operation.value, key, (response) => this.showDocument(response), () => this.clearDocument());
  }

  protected saveDocument(): void {
    const bytes = this.documentBytes;
    if (!bytes || bytes.byteLength === 0) return;
    const copy = new ArrayBuffer(bytes.byteLength);
    new Uint8Array(copy).set(bytes);
    const url = URL.createObjectURL(new Blob([copy], { type: 'application/octet-stream' }));
    const anchor = document.createElement('a');
    anchor.href = url;
    anchor.download = 'documento-sintetico.txt';
    anchor.rel = 'noopener';
    document.body.append(anchor);
    anchor.click();
    anchor.remove();
    URL.revokeObjectURL(url);
  }

  private async adoptKey(pending: Promise<CryptoKey>): Promise<void> {
    try {
      this.deviceKey = await pending;
      this.deviceReady.set(true);
      this.activity.message.set('Clave lista en memoria.');
    } catch {
      this.activity.message.set('No se pudo usar esa clave privada.');
    }
  }

  private showDocument(response: HttpResponse<ArrayBuffer>): void {
    const copy = new Uint8Array(response.body?.byteLength ?? 0);
    if (response.body) copy.set(new Uint8Array(response.body));
    this.documentBytes = copy;
    this.canSave.set(copy.byteLength > 0);
    let preview = '';
    try {
      const text = new TextDecoder('utf-8', { fatal: true }).decode(copy);
      preview = text.length > 4000 ? `${text.slice(0, 4000)}…` : text;
    } catch {
      preview = '';
    }
    this.preview.set(preview);
    this.activity.done(response.status, `Documento recibido, ${copy.byteLength} bytes.`);
  }

  private clearDocument(): void {
    this.preview.set('');
    this.canSave.set(false);
    this.documentBytes = null;
  }

  private prepared(): string | null {
    this.rit.setValue(this.rit.value.trim());
    if (this.rit.invalid) {
      this.activity.message.set('Ingresa un RIT con el formato C-100-2026.');
      return null;
    }
    return this.rit.value;
  }
}
