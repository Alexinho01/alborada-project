export interface Registro {
  fecha: string
  nombre: string | null
  correo: string | null
  rol: string | null
  accion: string
  detalle: string | null
  tipo: string | null
}

export const tipos: Record<string, string> = {
  DINERO: 'Dinero',
  BENEFICIARIOS: 'Beneficiarios',
  ASISTENCIA: 'Asistencia',
  AVISOS: 'Avisos y calendario',
  CUENTAS: 'Cuentas',
  ENTRADAS: 'Entradas y consultas',
}

const frases: Record<string, string> = {
  REGISTRAR_PAGO: 'Registró un pago',
  ANULAR_PAGO: 'Anuló un pago',
  CARGAR_SALDO: 'Cargó saldo',
  CREAR_COBRO: 'Creó un cobro',
  CREAR_COBROS: 'Se crearon las cuotas',
  EDITAR_COBRO: 'Corrigió un cobro',
  ANULAR_COBRO: 'Anuló un cobro',
  AGREGAR_CREDENCIAL: 'Agregó una credencial',
  ANULAR_CREDENCIAL: 'Anuló una credencial',
  CAMBIAR_VALOR: 'Cambió un valor',
  CREAR_BENEFICIO: 'Creó un beneficio',
  EDITAR_BENEFICIO: 'Corrigió un beneficio',
  ANULAR_BENEFICIO: 'Anuló un beneficio',
  CREAR_CAMPAMENTO: 'Creó un campamento',
  EDITAR_CAMPAMENTO: 'Corrigió un campamento',
  ANULAR_CAMPAMENTO: 'Anuló un campamento',
  REGISTRAR_ABONO: 'Registró un pago de campamento',
  ANOTAR_VENTA: 'Anotó una venta',
  ANULAR_VENTA: 'Anuló una venta',
  ENVIAR_COMPRA: 'Envió una compra',
  ELEGIR_TESORERO_UNIDAD: 'Eligió al tesorero de unidad',
  ACEPTAR_COMPRA: 'Aceptó una compra',
  RECHAZAR_COMPRA: 'Rechazó una compra',
  TRANSFERIR_RENDICION: 'Registró la transferencia de una rendición',
  ANOTAR_GASTO: 'Anotó un gasto',
  ANULAR_GASTO: 'Anuló un gasto',
  PEDIR_DINERO: 'Pidió más dinero',
  ACEPTAR_SOLICITUD: 'Aceptó una solicitud de dinero',
  RECHAZAR_SOLICITUD: 'Rechazó una solicitud de dinero',
  INSCRIBIR_BENEFICIARIO: 'Inscribió a un beneficiario',
  PEDIR_CAMBIO: 'Pidió un receso, retiro, vuelta o cambio de unidad',
  ACEPTAR_CAMBIO: 'Confirmó un receso, retiro, vuelta o cambio de unidad',
  RECHAZAR_CAMBIO: 'Rechazó un receso, retiro, vuelta o cambio de unidad',
  CANCELAR_CAMBIO: 'Canceló un receso, retiro, vuelta o cambio de unidad',
  APLICAR_CAMBIO: 'Llegó la fecha de un receso, retiro o vuelta',
  EDITAR_BENEFICIARIO: 'Corrigió los datos de un beneficiario',
  AGREGAR_APODERADO: 'Agregó un apoderado',
  QUITAR_APODERADO: 'Quitó un apoderado',
  EDITAR_PROGRESION: 'Corrigió patrulla, etapa o papeles',
  EDITAR_CONTACTO: 'Cambió un contacto de emergencia',
  CREAR_PATRULLA: 'Creó una patrulla',
  EDITAR_PATRULLA: 'Corrigió una patrulla',
  QUITAR_PATRULLA: 'Quitó una patrulla',
  PASAR_LISTA: 'Pasó la lista',
  PUBLICAR_NOTICIA: 'Publicó un aviso',
  CORREGIR_NOTICIA: 'Corrigió un aviso',
  QUITAR_NOTICIA: 'Quitó un aviso',
  CREAR_EVENTO: 'Ingresó un evento',
  EDITAR_EVENTO: 'Corrigió un evento',
  QUITAR_EVENTO: 'Quitó un evento',
  CREAR_USUARIO: 'Creó una cuenta',
  EDITAR_USUARIO: 'Corrigió una cuenta',
  EDITAR_MIS_DATOS: 'Corrigió sus propios datos',
  DESACTIVAR_CUENTA: 'Desactivó una cuenta',
  ACTIVAR_CUENTA: 'Activó una cuenta',
  AGREGAR_ROL: 'Agregó un rol',
  QUITAR_ROL: 'Quitó un rol',
  GENERAR_ENLACE: 'Creó un enlace de contraseña',
  CREAR_CONTRASENA: 'Creó su contraseña',
  BLOQUEAR_CUENTA: 'Se bloqueó su cuenta',
  ENTRAR: 'Entró a la app',
  SALIR: 'Salió de la app',
  CAMBIAR_ROL: 'Cambió de rol',
  VER_USUARIOS: 'Vio las cuentas',
  VER_REGISTRO: 'Vio el registro de cambios',
}

// Una acción nueva del servidor se muestra igual
export const frase = (accion: string) => frases[accion] ?? (accion.charAt(0) + accion.slice(1).toLowerCase()).replaceAll('_', ' ')
