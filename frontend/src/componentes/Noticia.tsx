import type { Noticia as Datos } from '../tipos'
import { fecha } from '../formato'
import { coloresDeUnidad } from '../tema/unidades'
import '../noticias.css'

interface Props {
  noticia: Pick<Datos, 'titulo' | 'texto' | 'unidad' | 'autor' | 'fecha'>
  nivel?: 2 | 3
  resumida?: boolean
  children?: React.ReactNode
}

// El texto va como texto: nunca como HTML
export default function Noticia({ noticia, nivel = 2, resumida, children }: Props) {
  const Titulo = `h${nivel}` as const
  const color = noticia.unidad ? coloresDeUnidad(noticia.unidad) : null
  return (
    <article className="noticia">
      <Titulo className="noticia-titulo">{noticia.titulo}</Titulo>
      <p className="noticia-datos">
        <span>
          {color && <span aria-hidden className="noticia-punto" style={{ background: color.fondo, borderColor: color.borde }} />}
          {noticia.unidad ?? 'Grupo'}
        </span>
        <span>{noticia.autor}</span>
        <span>{fecha(noticia.fecha)}</span>
      </p>
      <p className={resumida ? 'noticia-texto noticia-resumida' : 'noticia-texto'}>{noticia.texto}</p>
      {children}
    </article>
  )
}
