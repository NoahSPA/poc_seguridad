import { TaskView } from './models';

export const TASKS: readonly TaskView[] = [
  {
    id: 'publica', path: 'publica', label: 'Pública', title: 'Consulta pública', hint: 'Prueba C-100-2026 u O-200-2026.',
    explanation: 'Consulta el catálogo público por RIT.', useCase: 'UC-01',
    pillars: ['A Autenticación', 'H APIs'],
  },
  {
    id: 'alta-publica', path: 'alta-publica', label: 'Alta pública', title: 'Crear causa pública', hint: 'consulta-demo registra un RIT de su tribunal.',
    explanation: 'Registra una causa pública del tribunal de la sesión.', useCase: 'UC-08',
    pillars: ['B Autorización', 'D Cliente', 'H APIs'],
  },
  {
    id: 'reservada', path: 'reservada', label: 'Reservada', title: 'Acceso reservado', hint: 'Prueba C-310-2026. Otra sesión recibe denegación.',
    explanation: 'Comprueba el acceso de esta sesión a la causa.', useCase: 'UC-02',
    pillars: ['B Autorización', 'H APIs'],
  },
  {
    id: 'alta-reservada', path: 'alta-reservada', label: 'Alta reservada', title: 'Crear causa reservada', hint: 'lector-civil registra un RIT de su tribunal.',
    explanation: 'Registra una causa reservada del tribunal de la sesión.', useCase: 'UC-09',
    pillars: ['B Autorización', 'D Cliente', 'H APIs'],
  },
  {
    id: 'verificacion', path: 'verificacion', label: 'Verificar', title: 'Verificar documento', hint: 'El servidor autentica el sobre y responde vacío.',
    explanation: 'Autentica el sobre y responde vacío.', useCase: 'UC-03',
    pillars: ['C Integridad', 'E Cifrado'],
  },
  {
    id: 'descarga', path: 'descarga', label: 'Descargar', title: 'Descarga protegida', hint: 'Firma el desafío con la clave privada de la cuenta.',
    explanation: 'Firma el desafío y entrega el documento autorizado.', useCase: 'UC-02 · UC-03 · UC-04',
    pillars: ['B Autorización', 'C Integridad', 'E Cifrado'],
  },
  {
    id: 'delegacion', path: 'delegacion', label: 'Delegar', title: 'Delegar lectura', hint: 'lector-civil concede C-310-2026 a consulta-demo.',
    explanation: 'Concede lectura temporal de una causa reservada.', useCase: 'UC-06',
    pillars: ['B Autorización', 'G Pesquisa'],
  },
  {
    id: 'revocacion', path: 'revocacion', label: 'Revocar', title: 'Revocar permiso', hint: 'El otorgante confirma la revocación.',
    explanation: 'El otorgante revoca un permiso vigente.', useCase: 'UC-05',
    pillars: ['B Autorización', 'G Pesquisa'],
  },
  {
    id: 'simulacion', path: 'simulacion', label: 'Simulación', title: 'Simulación', hint: 'soporte-demo recibe el ejemplo sintético.',
    explanation: 'Muestra el ejemplo sintético de soporte.', useCase: 'UC-04',
    pillars: ['B Autorización', 'H APIs'],
  },
  {
    id: 'excepcional', path: 'excepcional', label: 'Excepcional', title: 'Acceso excepcional', hint: 'admin-demo concede C-310-2026 a soporte-demo.',
    explanation: 'Un administrador concede acceso con motivo, ticket y plazo.', useCase: 'UC-04',
    pillars: ['B Autorización', 'G Pesquisa'],
  },
  {
    id: 'auditoria', path: 'auditoria', label: 'Auditoría', title: 'Pesquisa de auditoría', hint: 'auditor-demo filtra la bitácora.',
    explanation: 'Filtra la bitácora. La pesquisa queda registrada.', useCase: 'UC-07',
    pillars: ['G Pesquisa'],
  },
];
