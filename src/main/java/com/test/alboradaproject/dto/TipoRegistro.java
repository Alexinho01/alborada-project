package com.test.alboradaproject.dto;

import java.util.Arrays;
import java.util.List;

// Qué acciones del registro entran en cada tipo. ENTRADAS incluye además toda consulta (VER_*)
public enum TipoRegistro {
    DINERO("REGISTRAR_PAGO", "ANULAR_PAGO", "CAMBIAR_VALOR", "CREAR_COBROS", "CREAR_COBRO", "EDITAR_COBRO",
            "ANULAR_COBRO", "CREAR_BENEFICIO", "EDITAR_BENEFICIO", "ANULAR_BENEFICIO", "ANOTAR_VENTA",
            "ANULAR_VENTA", "CARGAR_SALDO", "AGREGAR_CREDENCIAL", "ANULAR_CREDENCIAL", "ENVIAR_COMPRA",
            "ACEPTAR_COMPRA", "RECHAZAR_COMPRA", "ELEGIR_TESORERO_UNIDAD", "TRANSFERIR_RENDICION",
            "ANOTAR_GASTO", "ANULAR_GASTO", "PEDIR_DINERO", "ACEPTAR_SOLICITUD", "RECHAZAR_SOLICITUD",
            "CREAR_CAMPAMENTO", "EDITAR_CAMPAMENTO", "ANULAR_CAMPAMENTO", "REGISTRAR_ABONO"),
    BENEFICIARIOS("INSCRIBIR_BENEFICIARIO", "EDITAR_BENEFICIARIO", "AGREGAR_APODERADO", "QUITAR_APODERADO", "EDITAR_PROGRESION",
            "EDITAR_CONTACTO", "CREAR_PATRULLA", "EDITAR_PATRULLA", "QUITAR_PATRULLA", "PEDIR_CAMBIO", "ACEPTAR_CAMBIO",
            "RECHAZAR_CAMBIO", "CANCELAR_CAMBIO", "APLICAR_CAMBIO"),
    ASISTENCIA("PASAR_LISTA"),
    AVISOS("PUBLICAR_NOTICIA", "CORREGIR_NOTICIA", "QUITAR_NOTICIA", "CREAR_EVENTO", "EDITAR_EVENTO",
            "QUITAR_EVENTO"),
    CUENTAS("CREAR_USUARIO", "EDITAR_USUARIO", "DESACTIVAR_CUENTA", "ACTIVAR_CUENTA", "AGREGAR_ROL",
            "QUITAR_ROL", "GENERAR_ENLACE", "CREAR_CONTRASENA", "BLOQUEAR_CUENTA", "EDITAR_MIS_DATOS"),
    ENTRADAS("ENTRAR", "SALIR", "CAMBIAR_ROL");

    private final List<String> acciones;

    TipoRegistro(String... acciones) {
        this.acciones = List.of(acciones);
    }

    public List<String> acciones() {
        return acciones;
    }

    public static TipoRegistro de(String accion) {
        if (accion.startsWith("VER_")) {
            return ENTRADAS;
        }
        return Arrays.stream(values()).filter(t -> t.acciones.contains(accion)).findFirst().orElse(null);
    }
}
