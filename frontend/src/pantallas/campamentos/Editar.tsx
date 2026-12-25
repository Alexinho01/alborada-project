import { useParams } from 'react-router'
import type { Campamento, Posibles } from '../../campamentos'
import Forma from '../../componentes/campamentos/Forma'
import '../../campamentos.css'
import { Cargando, Fallo } from '../../componentes/Estados'
import { useCarga } from '../../useCarga'
import { useTitulo } from '../../useTitulo'

function DeEste({ id, posibles }: { id: string; posibles: Posibles }) {
  const { datos, error, reintentar } = useCarga<Campamento>(`/api/campamentos/${id}`)
  if (error) return <Fallo mensaje={error} reintentar={reintentar} />
  if (!datos) return <Cargando />
  if (datos.anulado) return <p>Este campamento está anulado y ya no se cambia.</p>
  return <Forma posibles={posibles} campamento={datos} />
}

export default function Editar() {
  const { id } = useParams()
  const { datos, error, reintentar } = useCarga<Posibles>('/api/campamentos/posibles')
  useTitulo(id ? 'Cambiar campamento' : 'Crear campamento')
  if (error) return <Fallo mensaje={error} reintentar={reintentar} />
  if (!datos) return <Cargando />
  return id ? <DeEste id={id} posibles={datos} /> : <Forma posibles={datos} />
}
