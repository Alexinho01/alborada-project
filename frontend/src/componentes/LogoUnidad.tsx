import { coloresDeUnidad, logoDeUnidad } from '../tema/unidades'

// El nombre va al lado, así que no se lee. Una unidad sin logo lleva un punto
export default function LogoUnidad({ unidad }: { unidad: string }) {
  const logo = logoDeUnidad(unidad)
  const { fondo, borde } = coloresDeUnidad(unidad)
  // En línea: el reset deja las imágenes en bloque
  const estilo = { display: 'inline-block', flexShrink: 0, verticalAlign: 'middle', marginInlineEnd: 7 }
  if (logo) return <img src={logo} alt="" width={22} height={22} style={estilo} />
  return <span aria-hidden style={{ ...estilo, width: 12, height: 12, borderRadius: '50%', background: fondo, border: `2px solid ${borde}` }} />
}
