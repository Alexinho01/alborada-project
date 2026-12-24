import { defineTheme } from '@astryxdesign/core/theme'

// Colores del manual de marca; lo demás son tonos derivados de ellos
const burdeo = '#5D111C'
const naranjo = '#EFA11C'
const cafe = '#2E1D15'
const rojo = '#AB0A0A'
const gris = '#8F8287'
const rosado = '#FAE2E0'
const crema = '#F6ECE6'

const acento: [string, string] = [burdeo, naranjo]
const texto: [string, string] = [cafe, crema]
const secundario: [string, string] = ['#5F4B41', '#CDB9AE']
const apagado: [string, string] = ['#9C8E87', '#7A6A61']

// Las etiquetas van en tonos suaves, con texto oscuro en claro y claro en oscuro
const etiqueta = (fondo: [string, string], letra: [string, string]) => ({
  backgroundColor: `light-dark(${fondo[0]}, ${fondo[1]})`,
  color: `light-dark(${letra[0]}, ${letra[1]})`,
})

export const alboradaTheme = defineTheme({
  name: 'alborada',
  typography: {
    body: { family: 'Montserrat', fallbacks: 'system-ui, sans-serif' },
    heading: { family: 'Rubik', fallbacks: 'system-ui, sans-serif' },
  },
  tokens: {
    '--font-weight-normal': '500',
    // Los títulos van en Rubik Bold
    '--text-heading-1-weight': '700',
    '--text-heading-2-weight': '700',
    '--text-heading-3-weight': '700',

    // Botones y campos cómodos para el dedo
    '--size-element-sm': '36px',
    '--size-element-md': '44px',
    '--size-element-lg': '48px',

    '--radius-inner': '4px',
    '--radius-element': '8px',
    '--radius-container': '12px',
    '--radius-page': '16px',

    '--color-background-body': ['#FFFFFF', '#17100C'],
    '--color-background-surface': ['#FFFFFF', '#1E1511'],
    '--color-background-card': ['#FFFFFF', '#261B15'],
    '--color-background-popover': ['#FFFFFF', '#2E221B'],
    '--color-background-muted': ['#F8F1EF', '#2E221B'],
    '--color-background-inverted': [cafe, crema],

    '--color-text-primary': texto,
    '--color-text-secondary': secundario,
    '--color-text-disabled': apagado,
    '--color-text-accent': acento,
    '--color-icon-primary': texto,
    '--color-icon-secondary': secundario,
    '--color-icon-disabled': apagado,
    '--color-icon-accent': acento,

    '--color-accent': acento,
    '--color-on-accent': ['#FFFFFF', cafe],
    '--color-accent-muted': [rosado, '#4A3213'],
    '--color-neutral': ['#2E1D1512', '#F6ECE61A'],
    '--color-tint-hover': ['black', 'white'],

    '--color-border': ['#EADCDA', '#43332A'],
    '--color-border-emphasized': ['#C9B4B0', '#5E4A3F'],
    '--color-border-control': gris,
    '--focus-outline-color': acento,

    '--color-overlay': ['#2E1D1566', '#0C080699'],
    '--color-overlay-hover': ['#2E1D150D', '#F6ECE612'],
    '--color-overlay-pressed': ['#2E1D151F', '#F6ECE61F'],
    '--color-skeleton': ['#EADCDA', '#43332A'],
    '--color-track': ['#EADCDA', '#43332A'],
    '--color-shadow': ['#2E1D151F', '#00000066'],

    '--color-error': [rojo, '#FF8A80'],
    '--color-on-error': ['#FFFFFF', cafe],
    '--color-error-muted': ['#FDE4E4', '#47150F'],
    '--color-on-error-muted': ['#8A0808', '#FFB4AE'],
    '--color-text-error': [rojo, '#FF9B93'],
    '--color-icon-error': [rojo, '#FF9B93'],
    '--color-border-error': [rojo, '#FF8A80'],
    '--color-background-error-inverted': [rojo, rojo],

    '--color-warning': [naranjo, naranjo],
    '--color-on-warning': [cafe, cafe],
    '--color-warning-muted': ['#FCEBCB', '#4A3408'],
    '--color-on-warning-muted': ['#5A3A05', '#FFD48A'],
    '--color-text-warning': ['#7A4E00', '#FFD48A'],
    '--color-icon-warning': ['#7A4E00', naranjo],
    '--color-border-warning': [naranjo, naranjo],

    '--color-success': ['#2E6B30', '#8FCB8F'],
    '--color-on-success': ['#FFFFFF', cafe],
    '--color-success-muted': ['#E0F0DC', '#21381F'],
    '--color-on-success-muted': ['#1F551F', '#BFE3BA'],
    '--color-text-success': ['#1F551F', '#BFE3BA'],
    '--color-icon-success': ['#2E6B30', '#8FCB8F'],
    '--color-border-success': ['#2E6B30', '#8FCB8F'],

    '--color-info': acento,
    '--color-on-info': ['#FFFFFF', cafe],
    '--color-info-muted': [rosado, '#4A3213'],
    '--color-on-info-muted': [burdeo, '#FFD48A'],
    '--color-text-info': acento,
    '--color-icon-info': acento,
    '--color-border-info': acento,
  },
  // Lo que va sobre la barra burdeo
  onDark: {
    tokens: {
      '--color-text-primary': '#FFFFFF',
      '--color-icon-primary': '#FFFFFF',
      '--color-icon-secondary': '#FFFFFF',
      '--focus-outline-color': '#FFFFFF',
    },
  },
  components: {
    'app-shell-header': { base: { backgroundColor: burdeo } },
    'top-nav': { base: { backgroundColor: burdeo } },
    'side-nav-item': {
      selected: {
        backgroundColor: `light-dark(${rosado}, ${naranjo})`,
        color: `light-dark(${burdeo}, ${cafe})`,
        fontWeight: '700',
      },
    },
    badge: {
      'variant:success': etiqueta(['#E0F0DC', '#21381F'], ['#1F551F', '#BFE3BA']),
      'variant:warning': etiqueta(['#FCE3AE', '#4A3408'], ['#4A2F00', '#FFD48A']),
      // Rojo lleno para que no se confunda con el burdeo de la marca
      'variant:error': etiqueta([rojo, rojo], ['#FFFFFF', '#FFFFFF']),
      'variant:neutral': etiqueta(['#ECE8E9', '#3D3437'], ['#453B3F', '#E4DCDF']),
    },
  },
})
