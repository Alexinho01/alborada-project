import type { Tipo } from '../../cambios'

// Carpa de noche, mochila que se va, sendero a otra unidad y sol que vuelve. Los de la maqueta
const dibujos: Record<Tipo, React.ReactNode> = {
  RECESO: (
    <>
      <path fill="#2e1d15" d="M0 0h120v70H0z" />
      <path fill="#fae2e0" d="M92 10a13 13 0 1 0 12 18 11 11 0 0 1-12-18z" />
      <circle cx="24" cy="14" r="1.8" fill="#fae2e0" />
      <circle cx="48" cy="9" r="1.5" fill="#fae2e0" />
      <circle cx="68" cy="20" r="1.5" fill="#fae2e0" />
      <path fill="#4a2a1e" d="M0 58h120v12H0z" />
      <path fill="#efa11c" d="M44 24l34 36H10z" />
      <path fill="#d18508" d="M44 24l34 36H56z" />
      <path fill="#5d111c" d="M44 38l11 22H33z" />
    </>
  ),
  RETIRO: (
    <>
      <path fill="#f3c9b8" d="M0 0h120v70H0z" />
      <circle cx="92" cy="34" r="15" fill="#efa11c" />
      <path fill="#8c3b33" d="M0 50q34-24 64-6t56-8v34H0z" />
      <path fill="#5d111c" d="M30 26a13 13 0 0 1 26 0v30H30z" />
      <path fill="#8a3a46" d="M34 40h18v12H34z" />
      <path fill="none" stroke="#2e1d15" strokeWidth="3" d="M37 15a6 6 0 0 1 12 0" />
      <path fill="#efa11c" d="M41 44h4v5h-4z" />
    </>
  ),
  UNIDAD: (
    <>
      <path fill="#dfeee2" d="M0 0h120v70H0z" />
      <path fill="#2f5b38" d="M18 14l13 20h-6l10 16H1l10-16H5zM102 14l13 20h-6l10 16H85l10-16h-6z" />
      <path fill="#264b2e" d="M0 48h120v22H0z" />
      <path fill="#f3c9b8" d="M50 70q2-12 12-16t2-12h6q6 10-4 15t-2 13z" />
      <path fill="#c98a5a" d="M58 18h26l8 7-8 7H58z" />
      <path fill="#8a5a34" d="M64 32h5v14h-5z" />
    </>
  ),
  VUELTA: (
    <>
      <path fill="#fff0d2" d="M0 0h120v70H0z" />
      <path fill="#efa11c" d="M34 52a26 26 0 0 1 52 0z" />
      <path stroke="#efa11c" strokeWidth="4" strokeLinecap="round" d="M60 8v9M26 20l6 6M94 20l-6 6" />
      <path fill="#264b2e" d="M0 52h120v18H0z" />
    </>
  ),
}

export default function Dibujo({ tipo, ancha }: { tipo: Tipo; ancha?: boolean }) {
  return (
    <svg className={ancha ? 'cb-esce ancha' : 'cb-esce'} viewBox="0 0 120 70" preserveAspectRatio="xMidYMid slice" aria-hidden>
      {dibujos[tipo]}
    </svg>
  )
}
