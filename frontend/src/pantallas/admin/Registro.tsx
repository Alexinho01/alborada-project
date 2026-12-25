import { useEffect, useState } from 'react'
import { Button } from '@astryxdesign/core/Button'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, type ErrorApi } from '../../api'
import Cambio from '../../componentes/admin/Cambio'
import { Cargando, Fallo } from '../../componentes/Estados'
import Tope from '../../componentes/Tope'
import { diasDesde, fechaBreve, hoyEnChile } from '../../formato'
import { tipos, type Registro } from '../../registro'
import { useCarga } from '../../useCarga'
import '../../dirigentes.css'
import '../../admin.css'

const POR_PAGINA = 50
const semana = new Intl.DateTimeFormat('es-CL', { weekday: 'long', timeZone: 'UTC' })

function titulo(dia: string) {
  const hace = diasDesde(dia)
  const nombre = hace === 0 ? 'Hoy' : hace === 1 ? 'Ayer' : semana.format(new Date(dia))
  return `${nombre[0].toUpperCase() + nombre.slice(1)}, ${fechaBreve(dia, hoyEnChile().slice(0, 4))}`
}

function Lista({ filtros }: { filtros: string }) {
  const primera = useCarga<Registro[]>(`/api/registro-cambios?${filtros}&pagina=0`)
  const [antiguos, setAntiguos] = useState<Registro[][]>([])
  const [error, setError] = useState('')
  const [pidiendo, setPidiendo] = useState(false)

  if (primera.error) return <Fallo mensaje={primera.error} reintentar={primera.reintentar} />
  if (!primera.datos) return <Cargando />

  const todos = [...primera.datos, ...antiguos.flat()]
  const dias = [...new Set(todos.map((c) => c.fecha.slice(0, 10)))]

  async function mas() {
    setError('')
    setPidiendo(true)
    try {
      const pagina = await api<Registro[]>('GET', `/api/registro-cambios?${filtros}&pagina=${antiguos.length + 1}`)
      setAntiguos([...antiguos, pagina])
    } catch (e) {
      setError((e as ErrorApi).message)
    }
    setPidiendo(false)
  }

  if (!todos.length) {
    return (
      <section className="caja">
        <p>No hay cambios con esos datos.</p>
      </section>
    )
  }
  return (
    <>
      {dias.map((dia) => (
        <section key={dia} className="dia-registro">
          <div className="cab">
            <h2>{titulo(dia)}</h2>
          </div>
          <div className="caja">
            {todos
              .filter((c) => c.fecha.startsWith(dia))
              .map((c, i) => (
                <Cambio key={i} cambio={c} />
              ))}
          </div>
        </section>
      ))}
      {error && <Fallo mensaje={error} reintentar={mas} />}
      {(antiguos.at(-1) ?? primera.datos).length === POR_PAGINA && <Button className="borde" label="Ver más antiguos" isLoading={pidiendo} onClick={mas} />}
    </>
  )
}

export default function RegistroDeCambios() {
  const [escrito, setEscrito] = useState('')
  const [buscar, setBuscar] = useState('')
  const [tipo, setTipo] = useState('')

  // Cada consulta queda anotada: se espera a que dejen de escribir
  useEffect(() => {
    const espera = setTimeout(() => setBuscar(escrito.trim()), 700)
    return () => clearTimeout(espera)
  }, [escrito])

  const filtros = new URLSearchParams({ ...(tipo && { tipo }), ...(buscar && { buscar }) }).toString()

  return (
    <>
      <Tope titulo="Registro de cambios" detalle="Quién hizo cada cambio y cuándo. No se puede editar ni borrar" />
      <div className="filtros">
        <div className="buscar">
          <TextInput label="Buscar por persona o cambio" value={escrito} onChange={(v) => setEscrito(v.slice(0, 100))} autoComplete="off" />
        </div>
        <div className="acc" role="group" aria-label="Qué cambios ver">
          {Object.entries(tipos).map(([valor, texto]) => (
            <button key={valor} type="button" className="fil" aria-pressed={tipo === valor} onClick={() => setTipo(tipo === valor ? '' : valor)}>
              {texto}
            </button>
          ))}
        </div>
      </div>
      <Lista key={filtros} filtros={filtros} />
    </>
  )
}
