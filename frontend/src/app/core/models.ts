export interface PublicCase {
  rit: string;
  tipoProcedimiento: string;
  tribunal: string;
  estado: string;
}

export interface CausaModelo {
  rit: string;
  tribunal: string;
  estado: string;
  clasificacion: string;
}

export interface DocumentoModelo {
  id: string;
  version: number;
  clasificacion: string;
}

export interface SimulacionModelo {
  efecto: string;
}

export interface ReglaModelo {
  efecto: string;
  beneficiario: string;
  fin: string | null;
  revocada: boolean;
}

export interface ReservedCaseCreated {
  rit: string;
  clasificacion: string;
}

export interface PublicCaseBody {
  rit: string;
  estado: string;
}

export interface ReservedCaseBody {
  rit: string;
}

export interface CsrfToken {
  headerName: string;
  token: string;
}

export interface Challenge {
  mensaje: string;
  expira: string;
}

export interface Receipt {
  id: string;
  rit: string;
  beneficiario: string;
  inicio: string;
  expira: string;
}

export interface SimulationFixture {
  modo: string;
  ejemplo: string;
}

export interface AuditEvent {
  id: string;
  ocurridoEn: string;
  usuario: string;
  accion: string;
  recurso: string | null;
  resultado: string;
  ip: string | null;
  dispositivoRef: string | null;
  delegacionId: string | null;
}

export interface AccountPermission {
  nombre: string;
  alcance: string;
  estado: string;
}

export interface AccountProfile {
  usuario: string;
  nombre: string;
  nacionalidad: string;
  rol: string;
  tribunal: string | null;
  proposito: string;
  permisos: AccountPermission[];
}

export interface TribunalState { activo: string | null; tribunales: string[]; }

export interface GrantBody {
  rit: string;
  beneficiario: string;
  duracionMinutos: number;
  motivo: string;
  ticket?: string;
}

export interface Attempt {
  id: number;
  label: string;
  status: number;
  text: string;
  at: string;
  outcome: 'VERIFICADO' | 'PARCIAL' | 'NO EVALUADO' | 'BLOQUEADO' | 'NO CUMPLE';
}

export interface TaskView {
  id: string;
  path: string;
  label: string;
  title: string;
  hint: string;
  explanation: string;
  useCase: string;
  pillars: readonly string[];
  positive: string;
  negative: string;
}
