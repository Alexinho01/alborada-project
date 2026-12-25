import { useState } from 'react'
import { Link } from 'react-router'
import { Button } from '@astryxdesign/core/Button'
import { api, type ErrorApi } from '../../api'
import { dia, opciones, queEs, situacionEnPalabras, type CambiosPersona, type Tipo } from '../../cambios'
import { useCarga } from '../../useCarga'
import { Cargando, Fallo } from '../Estados'
import LogoUnidad from '../LogoUnidad'
import Dibujo from './Dibujos'
import '../../cambios.css'

const textos: Record<Tipo, [string, (siguiente: string | null) => string]> = {
  RECESO: ['Se toma un tiempo', () => 'Deja de venir por un tiempo y después vuelve.'],
  RETIRO: ['Se retira del grupo', () => 'No va a seguir participando.'],
  UNIDAD: ['Pasa a otra unidad', (siguiente) => `La que sigue es ${siguiente}.`],
  VUELTA: ['Vuelve al grupo', () => 'Participa de nuevo en la unidad.'],
}

interface Props {
  id: number
  nombre: string
  unidad: string
  rol: string
}

export default function CambiosDe({ id, nombre, unidad, rol }: Props) {
  const { datos, error, reintentar } = useCarga<CambiosPersona>(`/api/beneficiarios/${id}/cambios`)
  const [aviso, setAviso] = useState('')
  const [fallo, setFallo] = useState('')
  const [cancelando, setCancelando] = useState(false)

  if (error) return <Fallo mensaje={error} reintentar={reintentar} />
  if (!datos) return <Cargando />
  const { pedido, rechazo, situacion } = datos
  const primero = nombre.split(' ')[0]
  const posibles = opciones(rol, situacion, datos.siguiente)

  async function cancelar(pedidoId: number) {
    setFallo('')
    setCancelando(true)
    try {
      await api('POST', `/api/cambios/${pedidoId}/cancelar`)
      setAviso('Pedido cancelado. Todo sigue igual.')
    } catch (e) {
      setFallo((e as ErrorApi).message)
    }
    setCancelando(false)
    reintentar()
  }

  return (
    <div className="cb">
      <div role="status">{aviso && <p className="aviso">{aviso}</p>}</div>
      <div className="caja cb-persona">
        <LogoUnidad unidad={unidad} />
        <div>
          <b>{unidad}</b>
          <span className="s">{situacion === 'PARTICIPA' ? 'Su unidad' : situacionEnPalabras(situacion, datos.desde)}</span>
        </div>
        <span className={situacion === 'PARTICIPA' ? 'et ok' : 'et'}>{situacion === 'PARTICIPA' ? 'Participa' : situacion === 'RECESO' ? 'En receso' : 'No participa'}</span>
      </div>
      {fallo && (
        <p className="rojo" role="alert">
          {fallo}
        </p>
      )}
      {pedido ? (
        <section className="caja cb-fila">
          <Dibujo tipo={pedido.tipo} />
          <div>
            <h2>
              {queEs[pedido.tipo]} {pedido.estado === 'PENDIENTE' ? 'pedido' : 'confirmado'}
            </h2>
            <p>
              {pedido.estado === 'ACEPTADO'
                ? `Rige desde el ${dia(pedido.desde)}.`
                : pedido.tipo === 'UNIDAD'
                  ? `${pedido.unidadNueva} tiene que aceptarlo.`
                  : 'Falta que el tesorero lo confirme. Aunque se demore, cuenta desde la fecha que pediste.'}
            </p>
            {pedido.puedeCancelar && <Button className="borde" label="Cancelar el pedido" isLoading={cancelando} onClick={() => cancelar(pedido.id)} />}
          </div>
        </section>
      ) : (
        <>
          {rechazo && (
            <p className="caja">
              <b>El pedido de {queEs[rechazo.tipo].toLowerCase()} fue rechazado.</b> Motivo: {rechazo.respuesta}
            </p>
          )}
          {!!posibles.length && (
            <section className="cb-que">
              <h2>¿Qué va a pasar con {primero}?</h2>
              <div>
                {posibles.map((t) => (
                  <Link key={t} className="caja cb-opcion" to={`/beneficiarios/${id}/cambios?tipo=${t}`}>
                    <Dibujo tipo={t} />
                    <b>{textos[t][0]}</b>
                    <span className="s">{textos[t][1](datos.siguiente)}</span>
                  </Link>
                ))}
              </div>
            </section>
          )}
        </>
      )}
    </div>
  )
}
