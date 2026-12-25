import type { Noticia as Datos } from '../tipos'
import { diasDesde, hace } from '../formato'
import insignia from '../tema/insignia.png'
import { coloresDeUnidad, logoDeUnidad } from '../tema/unidades'
import '../noticias.css'

interface Props {
  noticia: Pick<Datos, 'titulo' | 'texto' | 'unidad' | 'autor' | 'fecha'>
  nivel?: 2 | 3
  resumida?: boolean
  destacada?: boolean
  children?: React.ReactNode
}

// El texto va como texto: nunca como HTML
export default function Noticia({ noticia, nivel = 2, resumida, destacada, children }: Props) {
  const Titulo = `h${nivel}` as const
  const { unidad } = noticia
  return (
    <article className={destacada ? 'av av-destacada' : 'av'}>
      <div className="av-franja" style={{ background: unidad ? coloresDeUnidad(unidad).fondo : 'var(--marca-burdeo)' }}>
        <img src={(unidad && logoDeUnidad(unidad)) || insignia} alt="" />
      </div>
      <div className="av-cuerpo">
        <p className="av-nota">
          {unidad ?? 'Todo el grupo'}
          {diasDesde(noticia.fecha) < 7 && <b className="av-nuevo">Nuevo</b>}
        </p>
        <Titulo>{noticia.titulo}</Titulo>
        <p className={resumida ? 'av-texto av-resumida' : 'av-texto'}>{noticia.texto}</p>
        <p className="av-nota av-pie">
          {noticia.autor}, {hace(noticia.fecha)}
        </p>
        {children}
      </div>
    </article>
  )
}
