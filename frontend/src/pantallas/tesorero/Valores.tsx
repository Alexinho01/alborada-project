import { useState } from 'react'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { Selector } from '@astryxdesign/core/Selector'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, type ErrorApi } from '../../api'
import { Cargando, Fallo } from '../../componentes/Estados'
import DialogoMotivo from '../../componentes/tesorero/DialogoMotivo'
import Tope from '../../componentes/Tope'
import { fecha, hoyEnChile, mes, monto } from '../../formato'
import type { Planilla } from '../../planilla'
import { useAviso } from '../../useAviso'
import { useCarga } from '../../useCarga'
import { leerMonto } from './leerMonto'

interface Valor {
  id: number
  tipo: 'CUOTA_MENSUAL' | 'REGISTRO'
  monto: number
  desde: string
}

const nombres = { CUOTA_MENSUAL: 'Cuota mensual', REGISTRO: 'Credencial' }

interface Props {
  valores: Valor[]
  sinPagar: number
  listo: (aviso: string) => void
}

function Forma({ tipo, valores, sinPagar, listo }: Props & { tipo: Valor['tipo'] }) {
  const actual = hoyEnChile().slice(0, 7)
  const numeroMes = actual.slice(5)
  const abril = `${Number(actual.slice(0, 4)) + (numeroMes < '04' ? 0 : 1)}-04`
  // En febrero y marzo la credencial no se cobra
  const hayTemporada = numeroMes !== '02' && numeroMes !== '03'
  const temporada = Number(abril.slice(0, 4)) - 1
  const credencial = tipo === 'REGISTRO'

  const propios = valores.filter((v) => v.tipo === tipo).sort((a, b) => b.desde.localeCompare(a.desde))
  // La credencial de la temporada vale lo último que rige antes del abril siguiente
  const hoyRige = propios.find((v) => (credencial && hayTemporada ? v.desde.slice(0, 7) < abril : v.desde.slice(0, 7) <= actual))
  const siguiente = propios.find((v) => v.desde.slice(0, 7) === abril)

  const [texto, setTexto] = useState('')
  const [cuando, setCuando] = useState(hayTemporada ? 'hoy' : 'abril')
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)
  const [confirmando, setConfirmando] = useState(0)
  const desdeHoy = credencial && cuando === 'hoy'

  async function guardar(evento: React.FormEvent) {
    evento.preventDefault()
    setError('')
    const nuevo = leerMonto(texto)
    if (!nuevo) return setError('Escribe el valor nuevo, sin decimales.')
    if (desdeHoy) return nuevo === hoyRige?.monto ? setError('La credencial ya tiene ese valor.') : setConfirmando(nuevo)
    if (enviando) return
    setEnviando(true)
    try {
      await api('POST', '/api/valores', { tipo, monto: nuevo, mes: abril })
      setTexto('')
      listo(`${credencial ? 'Valor de la credencial guardado' : 'Valor guardado'}. Rige desde ${mes(abril)}.`)
    } catch (e) {
      setError((e as ErrorApi).message)
    }
    setEnviando(false)
  }

  return (
    <section>
      <div className="cab">
        <h2>{nombres[tipo]}</h2>
      </div>
      <div className="caja pila">
        <p className="n grande">{hoyRige ? monto(hoyRige.monto) : 'Sin valor'}</p>
        {siguiente && (
          <p className="et ok">
            Desde {mes(abril)}: {monto(siguiente.monto)}
          </p>
        )}
        <form className="pila" onSubmit={guardar} noValidate>
          <TextInput label={credencial ? 'Valor nuevo' : `Valor nuevo desde ${mes(abril)}`} value={texto} onChange={setTexto} inputMode="numeric" />
          {credencial && (
            <Selector
              label="Desde cuándo"
              options={[
                ...(hayTemporada ? [{ value: 'hoy', label: `Hoy, para la temporada ${temporada}` }] : []),
                { value: 'abril', label: `${mes(abril)}, para la temporada ${temporada + 1}` },
              ]}
              value={cuando}
              onChange={(v) => v && setCuando(v)}
            />
          )}
          {error && (
            <div role="alert">
              <Banner status="error" title={error} />
            </div>
          )}
          <div>
            <Button type="submit" variant="primary" label="Guardar valor nuevo" isLoading={enviando} />
          </div>
        </form>
        <p className="s">{credencial ? 'Cambia las credenciales sin pagar. Las pagadas quedan igual.' : 'También cambia las cuotas sin pagar de abril en adelante. Las pagadas quedan igual.'}</p>
      </div>
      {confirmando > 0 && (
        <DialogoMotivo
          titulo="¿Cambiar el valor de la credencial?"
          texto={`De ${hoyRige ? monto(hoyRige.monto) : 'sin valor'} a ${monto(confirmando)} desde hoy. Cambia ${sinPagar} ${sinPagar === 1 ? 'credencial' : 'credenciales'} sin pagar.`}
          accion="Cambiar valor"
          enviar={async (motivo) => {
            await api('POST', '/api/valores/credencial', { monto: confirmando, motivo })
            setTexto('')
            listo(`La credencial ahora vale ${monto(confirmando)}.`)
          }}
          cerrar={() => setConfirmando(0)}
        />
      )}
    </section>
  )
}

export default function Valores() {
  const valores = useCarga<Valor[]>('/api/valores')
  const planilla = useCarga<Planilla>('/api/planilla')
  const [aviso, setAviso] = useAviso()
  const error = valores.error || planilla.error

  function listo(texto: string) {
    setAviso(texto)
    valores.reintentar()
    planilla.reintentar()
  }

  const props = valores.datos && planilla.datos && {
    valores: valores.datos,
    sinPagar: planilla.datos.personas.flatMap((p) => p.deudas).filter((d) => d.tipo === 'REGISTRO' && d.estado === 'PENDIENTE').length,
    listo,
  }

  return (
    <>
      <Tope titulo="Valores" detalle="Los montos que se cobran hoy" aviso={aviso} />
      {error ? (
        <Fallo
          mensaje={error}
          reintentar={() => {
            valores.reintentar()
            planilla.reintentar()
          }}
        />
      ) : !props ? (
        <Cargando />
      ) : (
        <>
          <div className="dos-valores">
            <Forma tipo="CUOTA_MENSUAL" {...props} />
            <Forma tipo="REGISTRO" {...props} />
          </div>
          <section className="rep">
            <h2>Valores anteriores</h2>
            <div className="caja">
              {props.valores.length ? (
                <table className="tabla simple">
                  <thead>
                    <tr>
                      <th scope="col">Qué</th>
                      <th scope="col">Rige desde</th>
                      <th scope="col" className="r">
                        Monto
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {props.valores.map((v) => (
                      <tr key={v.id}>
                        <th scope="row">{nombres[v.tipo]}</th>
                        <td>{v.desde.endsWith('-01') ? mes(v.desde.slice(0, 7)) : fecha(v.desde)}</td>
                        <td className="r">{monto(v.monto)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              ) : (
                <p>Todavía no hay valores.</p>
              )}
            </div>
          </section>
        </>
      )}
    </>
  )
}
