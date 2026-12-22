const centers = {
  'Nasr City': [30.056, 31.34],
  Maadi: [29.96, 31.26],
  Heliopolis: [30.09, 31.325],
}

export const districtCenter = (district) => centers[district] ?? [30.05, 31.24]

export async function searchPlaces(query, district, signal) {
  const [lat, lon] = districtCenter(district)
  const params = new URLSearchParams({ q: query.trim(), lat: String(lat), lon: String(lon) })
  const response = await fetch(`/api/reports/locations?${params}`, { signal, cache: 'no-store' })
  if (!response.ok) throw new Error('Address search unavailable')
  return response.json()
}
