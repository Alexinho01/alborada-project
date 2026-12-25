import { useEffect, useState } from 'react'
import { api, type ErrorApi } from '../../api'

const POR_PAGINA = 50

// Una lista que llega de a 50 y crece con "Ver más". Cambiar la ruta la empieza de nuevo
export function usePaginas<T extends { id: number }>(ruta: string) {
  const [pedido, setPedido] = useState({ ruta, pagina: 0, intento: 0 })
  const [cargado, setCargado] = useState<{ ruta: string; lista: T[]; hayMas: boolean }>()
  const [error, setError] = useState('')
  const pagina = pedido.ruta === ruta ? pedido.pagina : 0
  const { intento } = pedido

  useEffect(() => {
    let vigente = true
    setError('')
    api<T[]>('GET', `${ruta}${ruta.includes('?') ? '&' : '?'}pagina=${pagina}`)
      .then((nuevos) => {
        if (!vigente) return
        setCargado((antes) => ({
          ruta,
          lista: pagina && antes ? [...antes.lista, ...nuevos.filter((n) => !antes.lista.some((a) => a.id === n.id))] : nuevos,
          hayMas: nuevos.length === POR_PAGINA,
        }))
      })
      .catch((e: ErrorApi) => vigente && setError(e.message))
    return () => {
      vigente = false
    }
  }, [ruta, pagina, intento])

  const actual = cargado?.ruta === ruta ? cargado : undefined
  return {
    lista: actual?.lista,
    hayMas: !!actual?.hayMas,
    error,
    reintentar: () => setPedido({ ruta, pagina, intento: intento + 1 }),
    verMas: () => setPedido({ ruta, pagina: pagina + 1, intento }),
    recargar: () => {
      setCargado(undefined)
      setPedido({ ruta, pagina: 0, intento: intento + 1 })
    },
  }
}
