import { useState } from 'react'
import { Dialog } from '@astryxdesign/core/Dialog'
import { Button } from '@astryxdesign/core/Button'
import { api } from '../../api'
import type { Costo, Persona } from '../../campamentos'
import { hoyEnChile, monto } from '../../formato'
import { leerMonto } from '../../pantallas/tesorero/leerMonto'
import { mediosDirectos, nombreMedio, type MedioDirecto } from '../../planilla'
import DialogoForma from '../DialogoForma'
import FormaConBoleta from '../rendiciones/FormaConBoleta'
import '../../rendiciones.css'

// El pago de una persona; propone lo que le falta
export function AnotarPago({ id, persona, listo, cerrar }: { id: number; persona: Persona; listo: (aviso: string) => void; cerrar: () => void }) {
  const [valor, setValor] = useState(persona.falta.toLocaleString('es-CL'))
  const [medio, setMedio] = useState<MedioDirecto>()
  const [revisado, setRevisado] = useState(false)
  const cuanto = leerMonto(valor)
  const malMonto = !cuanto ? 'Escribe cuánto pagó.' : cuanto > persona.falta ? `Es más de lo que le falta: ${monto(persona.falta)}.` : ''

  return (
    <DialogoForma
      titulo={`Pago de ${persona.nombre}`}
      cerrar={cerrar}
      enviar={() => {
        setRevisado(true)
        if (malMonto || !medio) return false
        return api('POST', `/api/campamentos/${id}/abonos`, { deudaId: persona.deudaId, monto: cuanto, medio }).then(() => listo(`Anotado: ${persona.nombre} pagó ${monto(cuanto)}.`))
      }}
    >
      <div className="cam c-pila">
        <p>Le faltan {monto(persona.falta)}.</p>
        <label>
          ¿Cuánto pagó?
          <input value={valor} onChange={(e) => setValor(e.target.value)} inputMode="numeric" autoComplete="off" aria-invalid={revisado && !!malMonto} />
        </label>
        <p className="c-q" id="como">
          ¿Cómo pagó?
        </p>
        <div className="c-ops" role="group" aria-labelledby="como">
          {mediosDirectos.map((m) => (
            <button key={m} type="button" aria-pressed={medio === m} onClick={() => setMedio(m)}>
              {nombreMedio[m]}
            </button>
          ))}
        </div>
        <p className="c-rojo" role="alert">
          {revisado && (malMonto || (!medio && 'Elige cómo pagó.'))}
        </p>
      </div>
    </DialogoForma>
  )
}

// Lo que el grupo paga de un costo: es un gasto con boleta
export function PagoDeCosto({ id, costo, listo, cerrar }: { id: number; costo: Costo; listo: (aviso: string) => void; cerrar: () => void }) {
  const [hoy] = useState(hoyEnChile)
  const [valor, setValor] = useState('')
  const [fecha, setFecha] = useState(hoy)
  const [revisado, setRevisado] = useState(false)
  const cuanto = leerMonto(valor)
  const titulo = `Pago de ${costo.nombre.toLowerCase()}`
  const problema = !cuanto ? 'Escribe cuánto se pagó.' : !fecha || fecha > hoy ? 'Elige una fecha hasta hoy.' : ''

  return (
    <Dialog isOpen onOpenChange={(si) => !si && cerrar()} purpose="form" width={480} maxHeight="90vh" aria-label={titulo}>
      <div className="dialogo">
        <h2>{titulo}</h2>
        <FormaConBoleta
          ruta="/api/gastos"
          enviar="Guardar"
          escrito={!!valor}
          datos={() => {
            setRevisado(true)
            return problema ? null : { que: costo.nombre, monto: cuanto, fecha, saleDe: 'COBRO', cobroId: id, costoId: costo.id }
          }}
          listo={() => listo(`Anotado: el grupo pagó ${monto(cuanto)} de ${costo.nombre.toLowerCase()}.`)}
        >
          <div className="cam ancho c-pila">
            <label>
              ¿Cuánto pagó el grupo?
              <input value={valor} onChange={(e) => setValor(e.target.value)} inputMode="numeric" autoComplete="off" />
            </label>
            <label>
              ¿Qué día se pagó?
              <input type="date" value={fecha} max={hoy} onChange={(e) => setFecha(e.target.value)} />
            </label>
            <p className="c-rojo" role="alert">
              {revisado && problema}
            </p>
          </div>
        </FormaConBoleta>
        <div className="acc">
          <Button variant="ghost" label="Cancelar" onClick={cerrar} />
        </div>
      </div>
    </Dialog>
  )
}
