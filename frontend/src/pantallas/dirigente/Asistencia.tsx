import { useState } from 'react'
import { useNavigate } from 'react-router'
import { Button } from '@astryxdesign/core/Button'
import { ordenar } from '../../componentes/dirigente/orden'
import TablaAsistencia from '../../componentes/dirigente/TablaAsistencia'
import { Cargando, Fallo } from '../../componentes/Estados'
import LogoUnidad from '../../componentes/LogoUnidad'
import Tope from '../../componentes/Tope'
import { deUnidad, periodoDe, periodos, ultimoSabado, type Asistencia as Datos, type Lista } from '../../dirigentes'
import { hoyEnChile } from '../../formato'
import type { Sesion } from '../../tipos'
import { useAviso } from '../../useAviso'
import { useCarga } from '../../useCarga'
import '../../dirigentes.css'

interface Unidad {
  id: number
  nombre: string
}

// Sin unidad es la propia
function Periodo({ unidad, indice, propia }: { unidad?: Unidad; indice: number; propia: boolean }) {
  const hoy = hoyEnChile()
  const periodo = periodos(hoy)[indice]
  const asistencia = useCarga<Datos>(`/api/asistencia?desde=${periodo.desde}&hasta=${periodo.hasta}${unidad ? `&unidadId=${unidad.id}` : ''}`)
  const lista = useCarga<Lista>(`/api/lista${unidad ? `?unidadId=${unidad.id}` : ''}`)
  const error = asistencia.error || lista.error
  if (error) return <Fallo mensaje={error} reintentar={() => { asistencia.reintentar(); lista.reintentar() }} />
  if (!asistencia.datos || !lista.datos) return <Cargando />
  if (!asistencia.datos.beneficiarios.length) return <p>Esta unidad todavía no tiene beneficiarios.</p>

  const { reuniones, beneficiarios } = asistencia.datos
  const fechas = [...new Set([...periodo.sabados, ...reuniones.map((r) => r.fecha)])].sort()
  return <TablaAsistencia fechas={fechas} reuniones={reuniones} filas={ordenar(beneficiarios, lista.datos.beneficiarios)} hoy={hoy} corrige={propia} />
}

function DeGrupo({ indice }: { indice: number }) {
  const { datos, error, reintentar } = useCarga<Unidad[]>('/api/unidades')
  const [elegida, setElegida] = useState<number>()
  if (error) return <Fallo mensaje={error} reintentar={reintentar} />
  if (!datos) return <Cargando />
  const unidad = datos.find((u) => u.id === elegida) ?? datos.find((u) => u.nombre === 'Scouts') ?? datos[0]
  return (
    <>
      <div className="hojas" role="group" aria-label="Elegir unidad">
        {datos.map((u) => (
          <button key={u.id} type="button" aria-pressed={u.id === unidad.id} onClick={() => setElegida(u.id)}>
            <LogoUnidad unidad={u.nombre} />
            {u.nombre}
          </button>
        ))}
      </div>
      <section className="caja plan">
        <Periodo key={`${indice}-${unidad.id}`} indice={indice} unidad={unidad} propia={false} />
      </section>
    </>
  )
}

export default function Asistencia({ sesion }: { sesion: Sesion }) {
  const irA = useNavigate()
  const hoy = hoyEnChile()
  const [indice, setIndice] = useState(() => periodoDe(hoy))
  const [aviso] = useAviso()
  const propia = deUnidad(sesion.rol)

  return (
    <>
      <Tope titulo="Asistencia" detalle={propia ? `Unidad ${sesion.unidad}` : undefined} aviso={aviso}>
        {propia && <Button variant="primary" label="Pasar lista" onClick={() => irA(`/asistencia/${ultimoSabado(hoy)}`)} />}
      </Tope>
      <div className="filtros">
        <div className="tabs" role="group" aria-label="Elegir meses">
          {periodos(hoy).map((p, i) => (
            <button key={p.nombre} type="button" aria-pressed={i === indice} onClick={() => setIndice(i)}>{p.nombre}</button>
          ))}
        </div>
      </div>
      {propia ? (
        <section className="caja">
          <Periodo key={indice} indice={indice} propia />
        </section>
      ) : (
        <DeGrupo indice={indice} />
      )}
    </>
  )
}
