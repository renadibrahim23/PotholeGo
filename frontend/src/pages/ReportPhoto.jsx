// Keep only a resized JPEG in the report, without the original file's location metadata.
export async function preparePhoto(file) {
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type) || file.size > 10 * 1024 * 1024) {
    throw new Error('Choose a JPEG, PNG or WebP photo up to 10 MB.')
  }
  const image = await createImageBitmap(file)
  const canvas = document.createElement('canvas')
  try {
    const scale = Math.min(1, 1280 / Math.max(image.width, image.height))
    canvas.width = Math.max(1, Math.round(image.width * scale))
    canvas.height = Math.max(1, Math.round(image.height * scale))
    const context = canvas.getContext('2d')
    context.fillStyle = '#fff'
    context.fillRect(0, 0, canvas.width, canvas.height)
    context.drawImage(image, 0, 0, canvas.width, canvas.height)
  } finally {
    image.close()
  }
  for (const quality of [0.82, 0.65, 0.5]) {
    const photo = canvas.toDataURL('image/jpeg', quality)
    // Base64 uses four characters for every three bytes. Allow up to 1 MB.
    if (photo.length * 3 / 4 <= 1024 * 1024) return photo
  }
  throw new Error('This photo is too large after resizing. Choose a smaller photo.')
}

export default function ReportPhoto({ photo }) {
  if (photo?.startsWith('data:image/jpeg;base64,')) {
    return <img className="report-photo" src={photo} alt="Photo of the reported issue" />
  }
  if (/^https?:\/\//i.test(photo)) {
    return <a href={photo} target="_blank" rel="noreferrer">View photo</a>
  }
  return null
}
