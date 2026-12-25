import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { Button } from '@astryxdesign/core/Button'
import { FilaEvento } from '../../componentes/calendario/Eventos'
import { Cargando, Fallo } from '../../componentes/Estados'
import LogoUnidad from '../../componentes/LogoUnidad'
import Noticia from '../../componentes/Noticia'
import Tope from '../../componentes/Tope'
import { conPatrullas, deUnidad, ultimoSabado, type Asistencia, type Lista, type Persona } from '../../dirigentes'
import type { Evento } from '../../eventos'
import { fecha, fechaBreve, hoyEnChile, monto } from '../../formato'
import insignia from '../../tema/insignia.png'
import { logoDeUnidad, unidades } from '../../tema/unidades'
import type { Noticia as Aviso, Sesion } from '../../tipos'
import { useCarga } from '../../useCarga'
import '../../calendario.css'
import '../../dirigentes.css'

interface PropsSeccion<T> {
  titulo: string
  enlace?: { a: string; texto: string }
  clase?: string
  carga: ReturnType<typeof useCarga<T>>
  // La caja la pone quien la usa cuando no es la blanca de siempre
  caja?: string
  children: (datos: T) => React.ReactNode
}

function Seccion<T>({ titulo, enlace, clase, carga, caja = 'caja', children }: PropsSeccion<T>) {
  return (
    <section className={clase}>
      <div className="cab">
        <h2>{titulo}</h2>
        {enlace && <Link to={enlace.a}>{enlace.texto}</Link>}
      </div>
      {carga.error || !carga.datos ? (
        <div className="caja">{carga.error ? <Fallo mensaje={carga.error} reintentar={carga.reintentar} /> : <Cargando />}</div>
      ) : (
        <div className={caja}>{children(carga.datos)}</div>
      )}
    </section>
  )
}

const faltas: [string, string, (p: Persona) => boolean][] = [
  ['cr', 'Credencial', (p) => p.credencialPagada],
  ['fi', 'Ficha médica', (p) => p.fichaMedica],
  ['im', 'Autorización de imagen', (p) => p.autorizaImagen],
]

function Resumen({ personas, unidad }: { personas: Persona[]; unidad: string | null }) {
  const patrullas = [...new Set(personas.flatMap((p) => (p.patrulla ? [p.patrulla.nombre] : [])))].sort()
  const conCredencial: [string, string | number] = ['Con credencial', `${personas.filter((p) => p.credencialPagada).length} de ${personas.length}`]
  const filas: [string, string | number][] = !unidad
    ? [conCredencial, ['Con las cuotas al día', `${personas.filter((p) => !p.atrasado).length} de ${personas.length}`]]
    : conPatrullas(unidad) && patrullas.length
      ? patrullas.map((n) => [`Patrulla ${n}`, personas.filter((p) => p.patrulla?.nombre === n).length])
      : [conCredencial]
  return (
    <>
      <div className="cab">
        <div>
          <p className="n">{personas.length}</p>
          <p>beneficiarios</p>
        </div>
        <img className="logo-g" src={(unidad && logoDeUnidad(unidad)) || insignia} alt="" />
      </div>
      {filas.map(([nombre, valor]) => (
        <div key={nombre} className="li">
          <span>{nombre}</span>
          <b>{valor}</b>
        </div>
      ))}
    </>
  )
}

function LesFalta({ personas }: { personas: Persona[] }) {
  return faltas.map(([clave, nombre, tiene]) => {
    const sin = personas.filter((p) => !tiene(p))
    const nombres = sin.slice(0, 3).map((p) => p.nombre.split(' ')[0]).join(', ')
    return (
      <Link key={clave} className="li falta" to={`/beneficiarios?falta=${clave}`}>
        <span>
          <b>{nombre}</b>
          <span className="s">{sin.length ? `${nombres}${sin.length > 3 ? ` y ${sin.length - 3} más` : ''}` : 'Todos la tienen'}</span>
        </span>
        <b>{sin.length}</b>
      </Link>
    )
  })
}

function UltimaLista({ asistencia, hoy }: { asistencia: Asistencia; hoy: string }) {
  const ultima = asistencia.reuniones.filter((r) => r.huboActividad && r.fecha <= hoy).at(-1)
  const marcas = asistencia.beneficiarios.flatMap((p) => p.marcas.filter((m) => m.fecha === ultima?.fecha))
  const vinieron = marcas.filter((m) => m.marca === 'VINO').length
  const sabado = ultimoSabado(hoy)
  const falta = !asistencia.reuniones.some((r) => r.fecha === sabado)
  return (
    <>
      {ultima && marcas.length ? (
        <>
          <p className="n sg">{Math.round((vinieron * 100) / marcas.length)} %</p>
          <p className="s">Vinieron {vinieron} de {marcas.length} el {fechaBreve(ultima.fecha, hoy.slice(0, 4))}</p>
        </>
      ) : (
        <p>Todavía no hay listas.</p>
      )}
      {falta && asistencia.beneficiarios.length > 0 && (
        <div className="li" style={{ borderTop: '1px solid var(--color-border)', paddingTop: 11, marginTop: 10 }}>
          <span>Falta pasar la lista del {fechaBreve(sabado, hoy.slice(0, 4))}</span>
          <Link className="lk" to={`/asistencia/${sabado}`}>Pasar lista</Link>
        </div>
      )}
    </>
  )
}

function DeLaUnidad({ hoy }: { hoy: string }) {
  const carga = useCarga<Asistencia>('/api/asistencia')
  return (
    <Seccion titulo="Asistencia" enlace={{ a: '/asistencia', texto: 'Ver todo' }} carga={carga}>
      {(datos) => <UltimaLista asistencia={datos} hoy={hoy} />}
    </Seccion>
  )
}

function Unidades({ personas }: { personas: Persona[] }) {
  return (
    <div className="seis">
      {unidades.map((u) => {
        const suyos = personas.filter((p) => p.unidad === u)
        const deuda = suyos.reduce((s, p) => s + (p.atrasado ?? 0), 0)
        return (
          <Link key={u} to={`/beneficiarios?unidad=${u}`}>
            <span className="s">
              <LogoUnidad unidad={u} />
              {u}
            </span>
            <span className="n">{suyos.length}</span>
            <span className="s">{suyos.filter((p) => p.credencialPagada).length} con credencial</span>
            <span className={deuda ? 'rojo' : 's'}>{deuda ? `Deben ${monto(deuda)}` : 'Al día'}</span>
          </Link>
        )
      })}
    </div>
  )
}

export default function Inicio({ sesion }: { sesion: Sesion }) {
  const irA = useNavigate()
  const [hoy] = useState(hoyEnChile)
  const propia = deUnidad(sesion.rol) ? sesion.unidad : null
  const grupo = !deUnidad(sesion.rol)
  const lista = useCarga<Lista>('/api/lista')
  const eventos = useCarga<Evento[]>('/api/eventos')
  const avisos = useCarga<Aviso[]>('/api/noticias')
  const dia = new Date(hoy).toLocaleDateString('es-CL', { weekday: 'long', timeZone: 'UTC' })

  return (
    <>
      <Tope titulo={`Hola, ${sesion.nombre.split(' ')[0]}`} pestana="Inicio" detalle={`${dia[0].toUpperCase()}${dia.slice(1)} ${fecha(hoy)}`}>
        {!grupo && <Button variant="primary" label="Pasar lista" onClick={() => irA(`/asistencia/${ultimoSabado(hoy)}`)} />}
      </Tope>
      <div className="g">
        <Seccion titulo={grupo ? 'Todo el grupo' : `Unidad ${propia}`} carga={lista} caja="caja burdeo">
          {(d) => <Resumen personas={d.beneficiarios} unidad={propia} />}
        </Seccion>
        <Seccion titulo="Próximos eventos" enlace={{ a: '/planificacion', texto: 'Ver todos' }} carga={eventos}>
          {(d) => {
            const vienen = d.filter((e) => e.fecha && (grupo || !e.unidad || e.unidad === propia)).slice(0, 3)
            return (
              <div className="calen">
                {!vienen.length && <p>No hay eventos por venir.</p>}
                {vienen.map((e, i) => (
                  <FilaEvento key={e.id} evento={e} hoy={hoy} grande={!i} />
                ))}
              </div>
            )
          }}
        </Seccion>
        <Seccion titulo="Les falta" carga={lista}>
          {(d) => <LesFalta personas={d.beneficiarios} />}
        </Seccion>
        {grupo ? (
          <Seccion titulo="Unidades" clase="tres" carga={lista}>
            {(d) => <Unidades personas={d.beneficiarios} />}
          </Seccion>
        ) : (
          <DeLaUnidad hoy={hoy} />
        )}
        <section className={grupo ? 'tres' : 'dos'}>
          <div className="cab">
            <h2>Avisos</h2>
            <Link to="/noticias">Ver todos</Link>
          </div>
          {avisos.error ? (
            <div className="caja">
              <Fallo mensaje={avisos.error} reintentar={avisos.reintentar} />
            </div>
          ) : !avisos.datos ? (
            <div className="caja">
              <Cargando />
            </div>
          ) : !avisos.datos.length ? (
            <div className="caja">
              <p>Todavía no hay avisos.</p>
            </div>
          ) : (
            <div className="avs">
              <ul>
                {avisos.datos.slice(0, 3).map((n, i) => (
                  <li key={n.id}>
                    <Noticia noticia={n} nivel={3} resumida destacada={i === 0} />
                  </li>
                ))}
              </ul>
            </div>
          )}
        </section>
      </div>
    </>
  )
}
