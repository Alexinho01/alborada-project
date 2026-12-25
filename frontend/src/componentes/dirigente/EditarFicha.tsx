import { useState } from 'react'
import { CheckboxInput } from '@astryxdesign/core/CheckboxInput'
import { Selector } from '@astryxdesign/core/Selector'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api } from '../../api'
import { conPatrullas, etapas, type Patrulla, type Persona } from '../../dirigentes'
import { useCarga } from '../../useCarga'
import DialogoForma from '../DialogoForma'
import { Cargando, Fallo } from '../Estados'

interface Props {
  persona: Persona
  cerrar: () => void
  listo: () => void
}

function ElegirPatrulla({ unidad, valor, cambiar }: { unidad: string; valor: string; cambiar: (v: string) => void }) {
  const { datos, error, reintentar } = useCarga<Patrulla[]>('/api/patrullas')
  if (error) return <Fallo mensaje={error} reintentar={reintentar} />
  if (!datos) return <Cargando />
  const opciones = [{ value: 'sin', label: 'Sin patrulla' }, ...datos.filter((p) => p.unidad === unidad).map((p) => ({ value: String(p.id), label: p.nombre }))]
  return <Selector label="Patrulla" value={valor} onChange={cambiar} options={opciones} />
}

export function EditarProgresion({ persona, cerrar, listo }: Props) {
  const [patrulla, setPatrulla] = useState(persona.patrulla ? String(persona.patrulla.id) : 'sin')
  const [etapa, setEtapa] = useState(persona.etapa ?? 'sin')
  const [ficha, setFicha] = useState(persona.fichaMedica)
  const [imagen, setImagen] = useState(persona.autorizaImagen)

  const enviar = () =>
    api('PUT', `/api/beneficiarios/${persona.id}/progresion`, {
      patrullaId: patrulla === 'sin' ? null : Number(patrulla),
      etapa: etapa === 'sin' ? null : etapa,
      fichaMedica: ficha,
      autorizaImagen: imagen,
    }).then(listo)

  return (
    <DialogoForma titulo="Patrulla, etapa y papeles" enviar={enviar} cerrar={cerrar}>
      {conPatrullas(persona.unidad) && <ElegirPatrulla unidad={persona.unidad} valor={patrulla} cambiar={setPatrulla} />}
      <Selector
        label="Etapa actual"
        value={etapa}
        onChange={setEtapa}
        options={[{ value: 'sin', label: 'Sin etapa' }, ...(etapas[persona.unidad] ?? []).map((e) => ({ value: e, label: e }))]}
      />
      <CheckboxInput label="Ficha médica entregada" value={ficha} onChange={setFicha} />
      <CheckboxInput label="Autorización de imagen entregada" value={imagen} onChange={setImagen} />
    </DialogoForma>
  )
}

export function EditarContacto({ persona, cerrar, listo }: Props) {
  const [nombre, setNombre] = useState(persona.contacto?.nombre ?? '')
  const [telefono, setTelefono] = useState(persona.contacto?.telefono ?? '')

  return (
    <DialogoForma titulo="Contacto de emergencia" enviar={() => api('PUT', `/api/beneficiarios/${persona.id}/contacto`, { nombre, telefono }).then(listo)} cerrar={cerrar}>
      <TextInput label="Nombre" value={nombre} onChange={setNombre} hasAutoFocus />
      <TextInput label="Teléfono" type="tel" value={telefono} onChange={setTelefono} />
      <p className="s">Un celular chileno. Deja los dos vacíos para borrarlo.</p>
    </DialogoForma>
  )
}
