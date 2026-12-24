import { Link } from '@astryxdesign/core/Link'
import { Cargando, Fallo } from '../componentes/Estados'
import Franja from '../componentes/Franja'
import ListaDeudas from '../componentes/ListaDeudas'
import type { Deuda } from '../tipos'
import type { useCarga } from '../useCarga'

export default function CredencialAncha({ datos, error, reintentar }: ReturnType<typeof useCarga<Deuda[]>>) {
  return (
    <>
      <Franja titulo="Mi credencial" />
      <div className="pc-sec pc-dos">
        <section>
          <p>
            <Link href="/perfil">Volver a Mi perfil</Link>
          </p>
          {error ? (
            <Fallo mensaje={error} reintentar={reintentar} />
          ) : !datos ? (
            <Cargando />
          ) : datos.length === 0 ? (
            <p className="pc-vacio">No tienes una credencial por pagar.</p>
          ) : (
            <ListaDeudas deudas={datos} />
          )}
        </section>
      </div>
    </>
  )
}
