import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { Button } from '@astryxdesign/core/Button'
import { TextInput } from '@astryxdesign/core/TextInput'
import { situacionEnPalabras, type Inactivo } from '../../cambios'
import Contactos from '../../componentes/dirigente/Contactos'
import { porPatrulla } from '../../componentes/dirigente/orden'
import Patrullas from '../../componentes/dirigente/Patrullas'
import Tabla from '../../componentes/dirigente/Tabla'
import { Cargando, Fallo } from '../../componentes/Estados'
import LogoUnidad from '../../componentes/LogoUnidad'
import Tope from '../../componentes/Tope'
import { colorPatrulla, conPatrullas, deUnidad, type Lista, type Persona } from '../../dirigentes'
import { sinTildes } from '../../palabras'
import { unidades } from '../../tema/unidades'
import type { Sesion } from '../../tipos'
import { useCarga } from '../../useCarga'
import '../../calendario.css'
import '../../dirigentes.css'

const faltas = {
  cr: ['Sin credencial', (p: Persona) => !p.credencialPagada],
  fi: ['Sin ficha médica', (p: Persona) => !p.fichaMedica],
  im: ['Sin autorización', (p: Persona) => !p.autorizaImagen],
} as const
type Falta = keyof typeof faltas

function Fuera({ lista, conUnidad }: { lista: Inactivo[]; conUnidad: boolean }) {
  if (!lista.length) return null
  return (
    <section className="caja" style={{ marginTop: 24 }}>
      <h2>En receso o retirados</h2>
      {lista.map((p) => (
        <div key={p.id} className="li">
          <span>
            <b>{p.nombre}</b>
            <span className="s">
              {conUnidad && `${p.unidad}. `}
              {situacionEnPalabras(p.situacion, p.desde)}
            </span>
          </span>
          <Link className="lk" to={`/beneficiarios/${p.id}`} aria-label={`Ficha de ${p.nombre}`}>
            Ver ficha
          </Link>
        </div>
      ))}
    </section>
  )
}

export default function Beneficiarios({ sesion }: { sesion: Sesion }) {
  const { datos, error, reintentar } = useCarga<Lista>('/api/lista')
  const irA = useNavigate()
  const [parametros] = useSearchParams()
  const [uni, setUni] = useState(parametros.get('unidad') ?? '')
  const [falta, setFalta] = useState(() => (Object.keys(faltas) as Falta[]).find((k) => k === parametros.get('falta')))
  const [hoja, setHoja] = useState<'lista' | 'contactos'>('lista')
  const [busca, setBusca] = useState('')
  const [patrulla, setPatrulla] = useState('')
  const [administrando, setAdministrando] = useState(false)

  const propia = deUnidad(sesion.rol) ? sesion.unidad : null
  const base = (datos?.beneficiarios ?? []).filter((p) => !uni || p.unidad === uni).sort(porPatrulla)
  const patrullas = [...new Map(base.flatMap((p) => (p.patrulla ? [[p.patrulla.nombre, p.patrulla.color] as const] : [])))].sort(([a], [b]) => a.localeCompare(b))
  const vistas = base.filter(
    (p) => (!patrulla || p.patrulla?.nombre === patrulla) && (!falta || faltas[falta][1](p)) && sinTildes(p.nombre).includes(sinTildes(busca.trim())),
  )
  const cuenta = patrullas.map(([n]) => `${n} ${base.filter((p) => p.patrulla?.nombre === n).length}`).join(', ')
  const detalle = !datos ? undefined : propia ? `${base.length} en ${propia}${cuenta && `. ${cuenta}`}` : `${base.length} ${uni ? `en ${uni}` : 'en todo el grupo'}`

  return (
    <>
      <Tope titulo="Beneficiarios" detalle={detalle}>
        <div className="acc">
          {conPatrullas(propia) && <Button className="borde" label="Administrar patrullas" onClick={() => setAdministrando(true)} />}
          <Button variant="primary" label="Inscribir" onClick={() => irA('/beneficiarios/inscribir')} />
        </div>
      </Tope>
      {error ? (
        <Fallo mensaje={error} reintentar={reintentar} />
      ) : !datos ? (
        <Cargando />
      ) : (
        <>
          {!propia && (
            <div className="hojas" role="group" aria-label="Elegir unidad">
              {['', ...unidades].map((u) => (
                <button key={u} type="button" aria-pressed={uni === u} onClick={() => { setUni(u); setPatrulla('') }}>
                  {u && <LogoUnidad unidad={u} />}
                  {u || 'Todos'}
                </button>
              ))}
            </div>
          )}
          <section className={propia ? 'caja' : 'caja plan'}>
            {!base.length ? (
              <p>{uni || propia ? 'Esta unidad todavía no tiene beneficiarios.' : 'Todavía no hay beneficiarios.'}</p>
            ) : (
              <>
                <div className="tabs" role="group" aria-label="Elegir qué ver" style={{ marginBottom: 16 }}>
                  <button type="button" aria-pressed={hoja === 'lista'} onClick={() => setHoja('lista')}>Lista</button>
                  <button type="button" aria-pressed={hoja === 'contactos'} onClick={() => setHoja('contactos')}>Contactos de emergencia</button>
                </div>
                <div className="filtros">
                  <div className="buscar">
                    <TextInput label="Buscar por nombre" value={busca} onChange={setBusca} />
                  </div>
                  <div className="acc">
                    {patrullas.map(([nombre, color]) => (
                      <button key={nombre} type="button" className="fil" aria-pressed={patrulla === nombre} onClick={() => setPatrulla(patrulla === nombre ? '' : nombre)}>
                        <i className="cua" style={{ background: colorPatrulla(color) }} />
                        {nombre}
                      </button>
                    ))}
                    {(Object.keys(faltas) as Falta[]).map((k) => (
                      <button key={k} type="button" className="fil" aria-pressed={falta === k} onClick={() => setFalta(falta === k ? undefined : k)}>
                        {faltas[k][0]} ({base.filter(faltas[k][1]).length})
                      </button>
                    ))}
                  </div>
                </div>
                <p className="solo-lector" role="status">{vistas.length} de {base.length}</p>
                {!vistas.length ? (
                  <p>Nadie coincide con esa búsqueda.</p>
                ) : hoja === 'contactos' ? (
                  <Contactos personas={vistas} />
                ) : (
                  <Tabla personas={vistas} cobros={datos.cobros} conUnidad={!propia && !uni} conMontos={sesion.rol !== 'ROLE_ASISTENTE_UNIDAD'} />
                )}
              </>
            )}
          </section>
          {sesion.rol !== 'ROLE_ASISTENTE_UNIDAD' && <Fuera lista={(datos.inactivos ?? []).filter((p) => !uni || p.unidad === uni)} conUnidad={!propia && !uni} />}
        </>
      )}
      {administrando && (
        <Patrullas
          cerrar={() => {
            setAdministrando(false)
            reintentar()
          }}
        />
      )}
    </>
  )
}
