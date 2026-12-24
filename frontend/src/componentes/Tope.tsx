import { useTitulo } from '../useTitulo'

interface Props {
  titulo: string
  pestana?: string
  detalle?: string
  aviso?: string
  children?: React.ReactNode
}

// Cabecera de las páginas con menú lateral
export default function Tope({ titulo, pestana = titulo, detalle, aviso, children }: Props) {
  useTitulo(pestana)
  return (
    <>
      <div className="tope">
        <div>
          <h1>{titulo}</h1>
          {detalle && <p className="s">{detalle}</p>}
        </div>
        {children}
      </div>
      {/* Siempre montado: así el lector de pantalla anuncia lo que llega */}
      <div role="status">{aviso && <p className="aviso">{aviso}</p>}</div>
    </>
  )
}
