// "7000", "7.000" o "$7.000"; cualquier otra cosa da 0
export const leerMonto = (texto: string) => (/^\s*\$?\s*(\d+|\d{1,3}(\.\d{3})+)\s*$/.test(texto) ? Number(texto.replace(/\D/g, '')) : 0)
