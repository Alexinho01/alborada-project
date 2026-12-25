// Iconos de trazo de la maqueta aprobada
const trazo = (dibujo: React.ReactNode) =>
  function Icono(props: React.SVGProps<SVGSVGElement>) {
    return (
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={2} strokeLinecap="round" strokeLinejoin="round" {...props}>
        {dibujo}
      </svg>
    )
  }

export const Casa = trazo(<path d="M4 11 12 4l8 7v9h-5v-6H9v6H4z" />)
export const Peso = trazo(
  <>
    <circle cx="12" cy="12" r="9" />
    <path d="M15 9c-.6-1-1.7-1.5-3-1.5-1.7 0-3 .8-3 2.2 0 3 6 1.6 6 4.6 0 1.4-1.3 2.2-3 2.2-1.3 0-2.4-.5-3-1.5M12 6v12" />
  </>,
)
export const Persona = trazo(
  <>
    <circle cx="12" cy="8" r="4" />
    <path d="M4 20c1-4 4-6 8-6s7 2 8 6" />
  </>,
)
export const Diario = trazo(
  <>
    <path d="M4 5h13v14H6a2 2 0 0 1-2-2zM17 9h3v8a2 2 0 0 1-3 1.700" />
    <path d="M7.500 9h6M7.500 13h6M7.500 16h3" />
  </>,
)
export const Grupo = trazo(
  <>
    <circle cx="9" cy="8" r="3" />
    <path d="M3 19c.5-3 3-5 6-5s5.5 2 6 5M16 5a3 3 0 0 1 0 6M18 14c2 .7 3 2.5 3 5" />
  </>,
)
export const Credencial = trazo(
  <>
    <rect x="3" y="5" width="18" height="14" rx="2" />
    <circle cx="8.5" cy="11" r="2" />
    <path d="M6 16c.5-1.5 4.5-1.5 5 0M14 10h4M14 14h4" />
  </>,
)
export const Cambio = trazo(<path d="M4 8h14l-3-3M20 16H6l3 3" />)
export const Puerta = trazo(<path d="M10 4H5v16h5M14 8l4 4-4 4M18 12H9" />)
export const Visto = trazo(<path d="m5 13 4 4L19 7" />)
export const Exclamacion = trazo(<path d="M12 6v8M12 18v.01" />)
export const Tarjeta = trazo(<path d="M3 7h18v12H3zM3 11h18M7 15h4" />)
export const Boleta = trazo(<path d="M6 3h12v18l-3-2-3 2-3-2-3 2zM9 8h6M9 12h6" />)
export const Entrada = trazo(<path d="M3 8h18v3a2 2 0 0 0 0 4v3H3v-3a2 2 0 0 0 0-4zM14 8v10" />)
export const Ajustes = trazo(
  <>
    <path d="M4 7h10M18 7h2M4 17h2M10 17h10" />
    <circle cx="16" cy="7" r="2.200" />
    <circle cx="8" cy="17" r="2.200" />
  </>,
)
export const Lineas = trazo(<path d="M6 3h12v18H6zM9 8h6M9 12h6M9 16h3" />)
export const Carpa = trazo(<path d="M12 4 3 20h18zM12 11l-4 9M12 11l4 9" />)
export const Bolsa = trazo(<path d="M4 8h16l-1 12H5zM9 11V6a3 3 0 0 1 6 0v5" />)
export const Cartera = trazo(<path d="M4 7h13a3 3 0 0 1 3 3v7a3 3 0 0 1-3 3H4zM4 7l10-4v4M15 13.500h5" />)
export const Rayas = trazo(<path d="M5 7h14M5 12h14M5 17h14" />)
export const Reloj = trazo(<path d="M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 7v5l3 2" />)
export const Equis = trazo(<path d="M6.5 6.5l11 11M17.5 6.5l-11 11" />)
export const Calendario = trazo(<path d="M4 6h16v14H4zM4 10h16M8 3v5M16 3v5M8 14h3M8 17h6" />)
export const Asistencia = trazo(<path d="M5 4h14v17H5zM9 3v3M15 3v3M8.5 13.5l2.5 2.5 4.5-5" />)
