import { Selector } from '@astryxdesign/core/Selector'
import { conMayuscula, haceMeses, nombreMes } from '../../rendiciones'

export default function SelectorMes({ valor, cambiar }: { valor: string; cambiar: (mes: string) => void }) {
  const meses = Array.from({ length: 12 }, (_, i) => haceMeses(i))
  return (
    <div className="elige-mes">
      <Selector label="Mes" value={valor} onChange={(v) => v && cambiar(v)} options={meses.map((m) => ({ value: m, label: conMayuscula(nombreMes(m)) }))} />
    </div>
  )
}
