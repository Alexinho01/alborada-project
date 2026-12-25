import { Link } from 'react-router'
import type { PorResponder } from '../../cambios'
import { useCarga } from '../../useCarga'
import '../../rendiciones.css'

// En el Inicio, cuando hay pedidos esperando. Lo que falla no se cuenta
export default function AvisoCambios() {
  const { datos } = useCarga<PorResponder[]>('/api/cambios')
  const cuantos = datos?.filter((c) => c.puedeResponder).length
  if (!cuantos) return null
  return (
    <div className="barra-pendientes">
      <span>
        {cuantos} {cuantos === 1 ? 'pedido' : 'pedidos'} de personas por responder
      </span>
      <Link className="lk" to="/cambios">
        Ver
      </Link>
    </div>
  )
}
