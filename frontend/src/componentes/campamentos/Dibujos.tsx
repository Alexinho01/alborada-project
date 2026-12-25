import { sinTildes } from '../../palabras'

export type TipoCosto = 'bus' | 'camion' | 'carpa' | 'comida' | 'otro'

// El nombre del costo decide el dibujo
export function tipoDe(nombre: string): TipoCosto {
  const n = sinTildes(nombre).toLowerCase()
  if (/camion/.test(n)) return 'camion'
  if (/\bbus/.test(n)) return 'bus'
  if (/estad|carpa|lugar|camping|recinto/.test(n)) return 'carpa'
  if (/comida|aliment|colacion|cocina/.test(n)) return 'comida'
  return 'otro'
}

const rueda = (cx: number) => (
  <>
    <circle cx={cx} cy="57" r="10" fill="#2e1d15" />
    <circle cx={cx} cy="57" r="4" fill="#cdb9ae" />
  </>
)

const dibujos: Record<TipoCosto, React.ReactNode> = {
  bus: (
    <>
      <path fill="#efa11c" d="M8 20a8 8 0 0 1 8-8h82a12 12 0 0 1 12 11l3 21v12H8z" />
      <path fill="#d18508" d="M8 44h105v12H8z" />
      <path fill="#fff4dc" d="M15 20h18v15H15zM38 20h18v15H38zM61 20h18v15H61zM85 20h14a5 5 0 0 1 5 4l2 11H85z" />
      {rueda(32)}
      {rueda(88)}
    </>
  ),
  camion: (
    <>
      <path fill="#8c2f3a" d="M6 10h68v46H6z" />
      <path fill="#74202c" d="M6 44h68v12H6z" />
      <path fill="#efa11c" d="M78 22h20l14 17v17H78z" />
      <path fill="#fff4dc" d="M84 28h11l8 11H84z" />
      {rueda(28)}
      {rueda(92)}
    </>
  ),
  carpa: (
    <>
      <path fill="#efa11c" d="M60 6l52 58H8z" />
      <path fill="#d18508" d="M60 6l52 58H80z" />
      <path fill="#2e1d15" d="M60 26l19 38H41z" />
      <path fill="#fae2e0" d="M60 26l-19 38h7z" />
    </>
  ),
  comida: (
    <>
      <path fill="#8f8287" d="M22 28h76v22a14 14 0 0 1-14 14H36a14 14 0 0 1-14-14z" />
      <path fill="#5f4b41" d="M22 50a14 14 0 0 0 14 14h48a14 14 0 0 0 14-14z" />
      <path fill="#2e1d15" d="M16 22h88v8H16z" />
      <path fill="none" stroke="#efa11c" strokeWidth="5" strokeLinecap="round" d="M46 14c-4-5 4-7 0-12M62 14c-4-5 4-7 0-12M78 14c-4-5 4-7 0-12" />
    </>
  ),
  otro: (
    <>
      <path fill="#c98a5a" d="M20 18h80v46H20z" />
      <path fill="#a86c40" d="M20 48h80v16H20z" />
      <path fill="#fae2e0" d="M52 18h16v46H52z" />
    </>
  ),
}

export function Dibujo({ tipo, chico }: { tipo: TipoCosto; chico?: boolean }) {
  return (
    <svg className={chico ? 'c-dib chi' : 'c-dib'} viewBox="0 0 120 70" aria-hidden="true">
      {dibujos[tipo]}
    </svg>
  )
}

const pino = (x: number, y: number, s: number, color: string) => (
  <>
    <path fill={color} d={`M${x} ${y - 70 * s}l${22 * s} ${34 * s}h${-11 * s}l${17 * s} ${28 * s}h${-56 * s}l${17 * s} ${-28 * s}h${-11 * s}z`} />
    <path fill="#2e1d15" d={`M${x - 4 * s} ${y - 8 * s}h${8 * s}v${10 * s}h${-8 * s}z`} />
  </>
)

const carpa = (x: number, y: number, s: number, a: string, b: string) => (
  <>
    <path fill={a} d={`M${x} ${y - 52 * s}l${58 * s} ${52 * s}h${-116 * s}z`} />
    <path fill={b} d={`M${x} ${y - 52 * s}l${58 * s} ${52 * s}h${-34 * s}z`} />
    <path fill="#2e1d15" d={`M${x} ${y - 34 * s}l${16 * s} ${34 * s}h${-32 * s}z`} />
  </>
)

export function Portada({ titulo, detalle, children }: { titulo: string; detalle: string; children?: React.ReactNode }) {
  return (
    <header className="c-port">
      <svg viewBox="0 0 1200 300" preserveAspectRatio="xMaxYMax slice" aria-hidden="true">
        <path fill="#5d111c" d="M0 0h1200v300H0z" />
        <path fill="#7a1f2a" d="M0 120q300-50 620 0t580-20v200H0z" />
        <circle cx="960" cy="92" r="50" fill="#efa11c" />
        <path fill="#8c3b33" d="M430 210q150-120 300-30 110-100 250-10 100-60 220-20v150H430z" />
        <path fill="#4a2a1e" d="M0 262q320-46 640-16t560-20v74H0z" />
        {pino(700, 250, 1, '#2f5b38')}
        {pino(752, 256, 1.3, '#264b2e')}
        {pino(1150, 246, 1.5, '#264b2e')}
        {pino(1096, 248, 1, '#2f5b38')}
        {carpa(860, 262, 1.25, '#efa11c', '#d18508')}
        {carpa(1010, 268, 1, '#fae2e0', '#e9a5a0')}
        <path fill="#ff8a1f" d="M936 276q-14-16 0-34 14 18 0 34z" />
        <path fill="#ffd98a" d="M936 276q-6-8 0-17 6 9 0 17z" />
        <path stroke="#2e1d15" strokeWidth="5" strokeLinecap="round" d="M922 280l28-6M922 274l28 6" />
      </svg>
      <div>
        <h1>{titulo}</h1>
        <p>{detalle}</p>
        {children}
      </div>
    </header>
  )
}
