const MAXIMO = 5 * 1024 * 1024
const LADO = 1600

// Las fotos se achican antes de subir; al redibujarlas se borra también la ubicación
export async function prepararBoleta(archivo: File): Promise<File> {
  if (archivo.type === 'application/pdf' || /\.pdf$/i.test(archivo.name)) {
    if (archivo.size > MAXIMO) throw new Error('El PDF pesa más de 5 MB. Sube uno más liviano o una foto de la boleta.')
    return archivo
  }
  const foto = await createImageBitmap(archivo, { imageOrientation: 'from-image' }).catch(() => {
    throw new Error('No pudimos abrir esa foto. Si es HEIC, mándala como JPG o sube una captura de pantalla.')
  })
  const escala = Math.min(1, LADO / Math.max(foto.width, foto.height))
  const lienzo = document.createElement('canvas')
  lienzo.width = Math.round(foto.width * escala)
  lienzo.height = Math.round(foto.height * escala)
  const dibujo = lienzo.getContext('2d')!
  // El JPG no tiene transparencia: sin fondo quedaría negro
  dibujo.fillStyle = '#fff'
  dibujo.fillRect(0, 0, lienzo.width, lienzo.height)
  dibujo.drawImage(foto, 0, 0, lienzo.width, lienzo.height)
  foto.close()
  const jpg = await new Promise<Blob | null>((listo) => lienzo.toBlob(listo, 'image/jpeg', 0.8))
  if (!jpg || jpg.size > MAXIMO) throw new Error('No pudimos achicar la foto. Prueba con otra.')
  return new File([jpg], 'boleta.jpg', { type: 'image/jpeg' })
}
