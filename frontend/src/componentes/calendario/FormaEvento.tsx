import { useRef, useState } from 'react'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import type { ISODateString } from '@astryxdesign/core/Calendar'
import { DateInput } from '@astryxdesign/core/DateInput'
import { Selector } from '@astryxdesign/core/Selector'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, type ErrorApi } from '../../api'
import { cuando, nombreTipo, type Evento, type Tipo } from '../../eventos'
import { leerMonto } from '../../pantallas/tesorero/leerMonto'
import { useCarga } from '../../useCarga'

// Con qué otros eventos choca la fecha elegida; se puede guardar igual
function Coincide({ desde, hasta, propio, hoy }: { desde: string; hasta: string; propio?: number; hoy: string }) {
  const { datos, error } = useCarga<Evento[]>(`/api/eventos?desde=${desde}&hasta=${hasta}`)
  const otros = datos?.filter((e) => e.id !== propio) ?? []
  return (
    <div className="ancho" role="status">
      {error && <p className="s">No pudimos revisar si hay otro evento esos días. Puedes guardarlo igual.</p>}
      {otros.length > 0 && (
        <p className="res">
          Esos días también está:{' '}
          {otros.map((e, i) => (
            <span key={e.id}>
              {i > 0 && ', '}
              <b>{e.nombre}</b> ({e.unidad ?? 'todo el grupo'}, {cuando(e, hoy)})
            </span>
          ))}
          . Puedes guardarlo igual.
        </p>
      )}
    </div>
  )
}

interface Props {
  // Sin evento es uno nuevo
  evento?: Evento
  // La unidad del dirigente; sin ella, el evento nuevo es de todo el grupo
  unidad: string | null
  hoy: string
  volver: (aviso?: string, fecha?: string) => void
}

export default function FormaEvento({ evento, unidad, hoy, volver }: Props) {
  const delGrupo = evento ? evento.unidadId === null : !unidad
  const [nombre, setNombre] = useState(evento?.nombre ?? '')
  const [tipo, setTipo] = useState<Tipo>(evento?.tipo ?? (delGrupo ? 'GRUPO' : 'UNIDAD'))
  const [encargado, setEncargado] = useState(evento ? (evento.encargado ?? '') : (unidad ?? 'Comité de apoderados'))
  const [fecha, setFecha] = useState(evento?.fecha ?? '')
  const [fin, setFin] = useState(evento?.fechaFin ?? '')
  const [valor, setValor] = useState(evento?.valor ? String(evento.valor) : '')
  const [revisado, setRevisado] = useState(false)
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)
  const enCurso = useRef(false)

  const finMalo = !!fin && (!fecha || fin < fecha)
  const problemas = {
    nombre: !nombre.trim() ? 'Escribe el nombre.' : nombre.trim().length > 200 ? 'El nombre puede tener hasta 200 letras.' : '',
    encargado: encargado.trim().length > 100 ? 'Puede tener hasta 100 letras.' : '',
    fin: finMalo ? 'Debe ser igual o después del inicio.' : '',
    valor: valor.trim() && !leerMonto(valor) ? 'Escribe solo el número, mayor que 0.' : '',
  }
  const estado = (campo: keyof typeof problemas) => (revisado && problemas[campo] ? { type: 'error' as const, message: problemas[campo] } : undefined)

  async function guardar(e: React.FormEvent) {
    e.preventDefault()
    setRevisado(true)
    setError('')
    if (Object.values(problemas).some(Boolean) || enCurso.current) return
    enCurso.current = true
    setEnviando(true)
    const datos = {
      nombre: nombre.trim(),
      tipo,
      fecha: fecha || null,
      fechaFin: fin || null,
      encargado: encargado.trim() || null,
      valor: leerMonto(valor) || null,
      unidadId: evento?.unidadId ?? null,
    }
    try {
      await api(evento ? 'PUT' : 'POST', evento ? `/api/eventos/${evento.id}` : '/api/eventos', datos)
      volver(evento ? 'Evento corregido.' : 'Evento agregado.', fecha)
    } catch (err) {
      setError((err as ErrorApi).message)
      enCurso.current = false
      setEnviando(false)
    }
  }

  return (
    <form className="caja forma" onSubmit={guardar} noValidate>
      <div className="ancho">
        <TextInput label="Nombre" value={nombre} onChange={setNombre} status={estado('nombre')} />
      </div>
      {!delGrupo && (
        <Selector
          label="Tipo"
          value={tipo}
          onChange={(v) => setTipo(v as Tipo)}
          options={(['UNIDAD', 'DISTRITO'] as const).map((t) => ({ value: t, label: nombreTipo[t] }))}
        />
      )}
      <TextInput label={delGrupo ? 'Organiza' : 'Encargado'} value={encargado} onChange={setEncargado} status={estado('encargado')} />
      <div>
        <DateInput label="Desde" value={(fecha || undefined) as ISODateString | undefined} onChange={(v) => setFecha(v ?? '')} hasClear />
        <p className="s">Déjala vacía si todavía no hay fecha.</p>
      </div>
      <div>
        <DateInput label="Hasta" value={(fin || undefined) as ISODateString | undefined} min={(fecha || undefined) as ISODateString | undefined} onChange={(v) => setFin(v ?? '')} hasClear status={estado('fin')} />
        <p className="s">Solo si dura más de un día.</p>
      </div>
      {fecha && !finMalo && <Coincide desde={fecha} hasta={fin || fecha} propio={evento?.id} hoy={hoy} />}
      <div className="ancho">
        <TextInput label="Valor por persona" value={valor} onChange={setValor} status={estado('valor')} />
        <p className="s">Vacío si es gratis. El cobro lo crea el tesorero.</p>
      </div>
      {error && (
        <div className="ancho" role="alert">
          <Banner status="error" title={error} />
        </div>
      )}
      <div className="ancho acc">
        <Button type="submit" variant="primary" label="Guardar evento" isLoading={enviando} />
      </div>
    </form>
  )
}
