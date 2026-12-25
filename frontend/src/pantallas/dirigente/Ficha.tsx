import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { Button } from '@astryxdesign/core/Button'
import { api } from '../../api'
import Apoderados from '../../componentes/dirigente/Apoderados'
import CobrosFicha from '../../componentes/dirigente/CobrosFicha'
import { EditarContacto, EditarProgresion } from '../../componentes/dirigente/EditarFicha'
import { Patrulla } from '../../componentes/dirigente/Tabla'
import { Cargando, Fallo } from '../../componentes/Estados'
import LogoUnidad from '../../componentes/LogoUnidad'
import Tope from '../../componentes/Tope'
import { deGrupo, deUnidad, periodoDe, periodos, type Asistencia, type Lista, type Persona } from '../../dirigentes'
import { celular, fecha, hoyEnChile, rutConPuntos } from '../../formato'
import type { Sesion } from '../../tipos'
import { useAviso } from '../../useAviso'
import { useCarga } from '../../useCarga'
import '../../dirigentes.css'

function AsistenciaDe({ persona, propia }: { persona: Persona; propia: boolean }) {
  const hoy = hoyEnChile()
  const { nombre, desde, hasta } = periodos(hoy)[periodoDe(hoy)]
  const [pedir] = useState(() => async () => {
    // Un dirigente de unidad no la indica; uno de grupo sí
    const unidad = propia ? undefined : (await api<{ id: number; nombre: string }[]>('GET', '/api/unidades')).find((u) => u.nombre === persona.unidad)
    return api<Asistencia>('GET', `/api/asistencia?desde=${desde}&hasta=${hasta}${unidad ? `&unidadId=${unidad.id}` : ''}`)
  })
  const { datos, error } = useCarga(pedir)
  const porcentaje = datos?.beneficiarios.find((p) => p.id === persona.id)?.porcentaje
  return <>{error ? 'No se pudo cargar' : !datos ? 'Cargando' : porcentaje === undefined || porcentaje === null ? 'Sin listas todavía' : `${porcentaje} % de ${nombre.toLowerCase()}`}</>
}

interface Props {
  persona: Persona
  sesion: Sesion
  recargar: () => void
}

function Contenido({ persona: p, sesion, recargar }: Props) {
  const [editando, setEditando] = useState<'progresion' | 'contacto'>()
  const [aviso, setAviso] = useAviso()
  const deSuUnidad = deUnidad(sesion.rol)
  // El administrador corrige patrulla, etapa y contacto; los apoderados siguen siendo de la unidad
  const edita = deSuUnidad || sesion.rol === 'ROLE_ADMIN'
  const corrigeDatos = deSuUnidad || deGrupo(sesion.rol) || sesion.rol === 'ROLE_ADMIN'
  const cerrar = () => setEditando(undefined)
  const listo = () => {
    setAviso('Cambios guardados.')
    recargar()
  }
  const datos: [string, React.ReactNode][] = [
    ['RUT', p.rut ? rutConPuntos(p.rut) : 'Sin RUT'],
    ['Nacimiento', p.fechaNacimiento ? `${fecha(p.fechaNacimiento)}, ${p.edad} años` : 'Sin fecha'],
    ['Dirección', p.direccion ?? 'Sin dirección'],
    ...(p.patrulla ? [['Patrulla', <Patrulla key="p" patrulla={p.patrulla} />] as [string, React.ReactNode]] : []),
    [
      'Etapa',
      <>
        {p.etapa ?? 'No tiene'}
        {p.etapaCorresponde && p.etapa !== p.etapaCorresponde && <span className="rojo" style={{ display: 'block' }}>Le corresponde {p.etapaCorresponde}</span>}
      </>,
    ],
    ['Asistencia', <AsistenciaDe key="a" persona={p} propia={deSuUnidad} />],
    ['Credencial', <span className={p.credencialPagada ? 'et ok' : 'et'}>{p.credencialPagada ? 'Pagada' : 'Falta'}</span>],
    ['Ficha médica', p.fichaMedica ? 'Entregada' : 'Falta'],
    ['Autorización de imagen', p.autorizaImagen ? 'Entregada' : 'Falta'],
  ]

  return (
    <>
      <div role="status">{aviso && <p className="aviso">{aviso}</p>}</div>
      <div className="ficha">
        <div className="pila">
          <section className="caja">
            <div className="cab">
              <h2>Datos</h2>
              <div className="acc">
                {corrigeDatos && <Button className="borde" label="Corregir datos" href={`/beneficiarios/${p.id}/corregir`} />}
                {edita && <Button className="borde" label="Corregir patrulla, etapa y papeles" onClick={() => { setAviso(''); setEditando('progresion') }} />}
              </div>
            </div>
            {datos.map(([nombre, valor]) => (
              <div key={nombre} className="li">
                <span className="s">{nombre}</span>
                <span>{valor}</span>
              </div>
            ))}
          </section>
          <section className="caja">
            <div className="cab">
              <h2>Contacto de emergencia</h2>
              {edita && <Button className="borde" label="Corregir contacto de emergencia" onClick={() => { setAviso(''); setEditando('contacto') }}>Corregir</Button>}
            </div>
            {p.contacto ? (
              <div className="li">
                <b>{p.contacto.nombre}</b>
                <a className="lk" href={`tel:${p.contacto.telefono}`}>{celular(p.contacto.telefono)}</a>
              </div>
            ) : (
              <p>Todavía no tiene contacto de emergencia.</p>
            )}
          </section>
          <Apoderados id={p.id} nombre={p.nombre} edita={deSuUnidad} />
        </div>
        {sesion.rol !== 'ROLE_ASISTENTE_UNIDAD' && <CobrosFicha id={p.id} />}
      </div>
      {editando === 'progresion' && <EditarProgresion persona={p} cerrar={cerrar} listo={listo} />}
      {editando === 'contacto' && <EditarContacto persona={p} cerrar={cerrar} listo={listo} />}
    </>
  )
}

export default function Ficha({ sesion }: { sesion: Sesion }) {
  const { id } = useParams()
  const { datos, error, reintentar } = useCarga<Lista>('/api/lista')
  const persona = datos?.beneficiarios.find((p) => p.id === Number(id))

  return (
    <>
      <Tope titulo={persona?.nombre ?? 'Beneficiario'} pestana="Beneficiario">
        <Link className="lk" to="/beneficiarios">Volver a Beneficiarios</Link>
      </Tope>
      {persona && (
        <p style={{ marginBottom: 16 }}>
          <LogoUnidad unidad={persona.unidad} />
          {persona.unidad}
        </p>
      )}
      {error ? (
        <Fallo mensaje={error} reintentar={reintentar} />
      ) : !datos ? (
        <Cargando />
      ) : !persona ? (
        <p>No encontramos a esta persona.</p>
      ) : (
        <Contenido key={persona.id} persona={persona} sesion={sesion} recargar={reintentar} />
      )}
    </>
  )
}
