import { Link, useParams, useSearchParams } from 'react-router'
import { opciones, type CambiosPersona, type Tipo } from '../../cambios'
import CambiosDe from '../../componentes/cambios/CambiosDe'
import Pedir from '../../componentes/cambios/Pedir'
import { Cargando, Fallo } from '../../componentes/Estados'
import Tope from '../../componentes/Tope'
import type { Lista } from '../../dirigentes'
import type { Planilla } from '../../planilla'
import type { Sesion } from '../../tipos'
import { useAviso } from '../../useAviso'
import { useCarga } from '../../useCarga'
import '../../cambios.css'

const titulos: Record<Tipo, (nombre: string, siguiente: string | null) => string> = {
  RECESO: (nombre) => `${nombre} se toma un tiempo`,
  RETIRO: (nombre) => `${nombre} se retira del grupo`,
  UNIDAD: (nombre, siguiente) => `${nombre} pasa a ${siguiente}`,
  VUELTA: (nombre) => `${nombre} vuelve al grupo`,
}

interface Quien {
  nombre: string
  unidad: string
}

function Paso({ id, quien, tipo, rol, volver }: { id: number; quien: Quien; tipo: Tipo; rol: string; volver: string }) {
  const { datos, error, reintentar } = useCarga<CambiosPersona>(`/api/beneficiarios/${id}/cambios`)
  const primero = quien.nombre.split(' ')[0]
  const sePuede = datos && !datos.pedido && opciones(rol, datos.situacion, datos.siguiente).includes(tipo)

  return (
    <>
      <Tope titulo={titulos[tipo](primero, datos?.siguiente ?? 'otra unidad')}>
        <Link className="lk" to={volver}>
          Volver
        </Link>
      </Tope>
      {error ? (
        <Fallo mensaje={error} reintentar={reintentar} />
      ) : !datos ? (
        <Cargando />
      ) : !sePuede ? (
        <p>Esto ya no se puede pedir. Vuelve para ver cómo está.</p>
      ) : (
        <Pedir id={id} {...quien} tipo={tipo} datos={datos} directo={rol === 'ROLE_TESORERO' || rol === 'ROLE_ADMIN'} volver={volver} />
      )}
    </>
  )
}

// El tesorero no tiene ficha: aquí marca un receso, un retiro o una vuelta. Los demás llegan desde la ficha
export default function DeUnaPersona({ sesion }: { sesion: Sesion }) {
  const id = Number(useParams().id)
  const tipo = useSearchParams()[0].get('tipo')
  const tesorero = sesion.rol === 'ROLE_TESORERO'
  const { datos, error, reintentar } = useCarga<Planilla | Lista>(tesorero ? '/api/planilla' : '/api/lista')
  const quien: Quien | undefined =
    datos && 'personas' in datos
      ? datos.personas.map((p) => ({ id: p.beneficiarioId, nombre: p.nombre, unidad: p.unidad ?? '' })).find((p) => p.id === id)
      : [...(datos?.beneficiarios ?? []), ...((datos as Lista | undefined)?.inactivos ?? [])].find((p) => p.id === id)
  const [aviso] = useAviso()
  const ficha = tesorero ? `/beneficiarios/${id}/cambios` : `/beneficiarios/${id}`

  if (quien && tipo && Object.hasOwn(titulos, tipo)) return <Paso id={id} quien={quien} tipo={tipo as Tipo} rol={sesion.rol} volver={ficha} />

  return (
    <>
      <Tope titulo={quien?.nombre ?? 'Beneficiario'} pestana="Beneficiario" aviso={aviso}>
        <Link className="lk" to="/beneficiarios">
          Volver a Beneficiarios
        </Link>
      </Tope>
      {error ? (
        <Fallo mensaje={error} reintentar={reintentar} />
      ) : !datos ? (
        <Cargando />
      ) : !quien ? (
        <p>No encontramos a esta persona.</p>
      ) : (
        <CambiosDe id={id} nombre={quien.nombre} unidad={quien.unidad} rol={sesion.rol} />
      )}
    </>
  )
}
