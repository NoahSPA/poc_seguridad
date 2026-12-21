import fs from 'node:fs';

const file = 'observatory/data/endpoints.json';
const endpoints = JSON.parse(fs.readFileSync(file, 'utf8'));
const matrix = {
  'API-UI': ['scripts/e2e-static-endpoints.ps1'],
  'API-PERFIL': ['ModeloCasosTest.puenteYConsultaDelModelo', 'ModeloCasosTest.rolCerradoNiegaLaSiguienteLlamadaYElLogoutInvalida'],
  'API-MODELO-PERMISOS': ['ModeloCasosTest.puenteYConsultaDelModelo'],
  'API-MODELO-CAUSAS': ['ModeloCasosTest.puenteYConsultaDelModelo', 'ModeloCasosTest.accesoPorTribunalYModificacion'],
  'API-MODELO-ALTA': ['ModeloCasosTest.altaPermiteElegirPublicaOReservadaYElServidorConservaLaClasificacion', 'ModeloCasosTest.puenteYConsultaDelModelo'],
  'API-MODELO-MODIFICAR': ['ModeloCasosTest.accesoPorTribunalYModificacion', 'ModeloCasosTest.rolCerradoNiegaLaSiguienteLlamadaYElLogoutInvalida'],
  'API-MODELO-DOCUMENTOS': ['ModeloCasosTest.documentoCifradoYSuModificacion'],
  'API-MODELO-DESCARGA': ['ModeloCasosTest.documentoCifradoYSuModificacion'],
  'API-MODELO-RESERVA': ['ModeloCasosTest.reservaAutorizacionYSimulacion'],
  'API-MODELO-LEVANTAR': ['ModeloCasosTest.reservaAutorizacionYSimulacion'],
  'API-MODELO-AUTORIZAR': ['ModeloCasosTest.reservaAutorizacionYSimulacion', 'ModeloCasosTest.falloForzadoDeAuditoriaRevierteGrant'],
  'API-MODELO-REVOCAR': ['ModeloCasosTest.reservaAutorizacionYSimulacion'],
  'API-MODELO-SIMULAR': ['ModeloCasosTest.reservaAutorizacionYSimulacion'],
  'API-MODELO-REGLAS': ['ModeloCasosTest.reservaAutorizacionYSimulacion'],
  'API-MODELO-ROL': ['ModeloCasosTest.asignarRolPermisoYModificarAsignacionYBorrador'],
  'API-MODELO-ROL-CIERRE': ['ModeloCasosTest.asignarRolPermisoYModificarAsignacionYBorrador'],
  'API-MODELO-USUARIO': ['ModeloCasosTest.altaYBajaDeUsuario'],
  'API-MODELO-USUARIO-BAJA': ['ModeloCasosTest.altaYBajaDeUsuario'],
  'API-MODELO-CATALOGO-PERMISOS': ['ModeloCasosTest.crearRolConPermisosMarcados'],
  'API-MODELO-ROL-DEFINICION': ['ModeloCasosTest.crearRolConPermisosMarcados'],
  'API-MODELO-PERMISO': ['ModeloCasosTest.asignarRolPermisoYModificarAsignacionYBorrador'],
};
const catalogIds = {
  'API-UI': ['SEC-026'],
  'API-PERFIL': ['SEC-001'],
  'API-MODELO-PERMISOS': ['SEC-001'],
  'API-MODELO-CAUSAS': ['SEC-002'],
  'API-MODELO-ALTA': ['SEC-036', 'SEC-037'],
  'API-MODELO-MODIFICAR': ['SEC-013'],
  'API-MODELO-DOCUMENTOS': ['SEC-024'],
  'API-MODELO-DESCARGA': ['SEC-024'],
  'API-MODELO-RESERVA': ['SEC-003'],
  'API-MODELO-LEVANTAR': ['SEC-003'],
  'API-MODELO-AUTORIZAR': ['SEC-008', 'SEC-024'],
  'API-MODELO-REVOCAR': ['SEC-010'],
  'API-MODELO-SIMULAR': ['SEC-020'],
  'API-MODELO-REGLAS': ['SEC-020'],
  'API-MODELO-ROL': ['SEC-011'],
  'API-MODELO-ROL-CIERRE': ['SEC-011'],
  'API-MODELO-USUARIO': ['SEC-034'],
  'API-MODELO-USUARIO-BAJA': ['SEC-034'],
  'API-MODELO-CATALOGO-PERMISOS': ['SEC-035'],
  'API-MODELO-ROL-DEFINICION': ['SEC-035'],
  'API-MODELO-PERMISO': ['SEC-035'],
};

for (const endpoint of endpoints) {
  if (catalogIds[endpoint.id]) endpoint.testIds = catalogIds[endpoint.id];
}
for (const id of ['API-UI', 'API-PERFIL', 'API-MODELO-PERMISOS', 'API-MODELO-CAUSAS', 'API-MODELO-DESCARGA']) {
  const endpoint = endpoints.find((item) => item.id === id);
  if (endpoint) endpoint.gaps = [];
}
fs.writeFileSync(file, `${JSON.stringify(endpoints, null, 2)}\n`);
console.log(`Sincronizados ${Object.keys(matrix).length} endpoints.`);
