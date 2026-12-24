import { fecha, mesCorto } from '../../formato'

// El plazo como hoja de calendario
export default function Dia({ iso }: { iso: string }) {
  return (
    <span className="dia" role="img" aria-label={`Plazo: ${fecha(iso)}`}>
      <span aria-hidden>{mesCorto(iso.slice(0, 7))}</span>
      <b aria-hidden>{Number(iso.slice(8, 10))}</b>
    </span>
  )
}
