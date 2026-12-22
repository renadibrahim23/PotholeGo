import test from 'node:test'
import assert from 'node:assert/strict'
import { searchPlaces } from '../src/places.js'

test('search sends the address and district center to the report API', async (t) => {
  const signal = new AbortController().signal
  const street = { address: 'شارع النصر, Maadi, Cairo', latitude: 29.968, longitude: 31.275 }
  t.mock.method(globalThis, 'fetch', async (url, options) => {
    assert.ok(url.startsWith('/api/reports/locations?'))
    const params = new URL(url, 'http://localhost').searchParams
    assert.equal(params.get('q'), 'شارع النصر')
    assert.equal(params.get('lat'), '29.96')
    assert.equal(params.get('lon'), '31.26')
    assert.equal(options.signal, signal)
    assert.notEqual(options.credentials, 'omit')
    return Response.json([street])
  })
  assert.deepEqual(await searchPlaces('  شارع النصر ', 'Maadi', signal), [street])
})

test('no matches and a provider failure are distinct outcomes', async (t) => {
  const fetch = t.mock.method(globalThis, 'fetch', async () => Response.json([]))
  assert.deepEqual(await searchPlaces('Missing street'), [])
  fetch.mock.mockImplementation(async () => new Response(null, { status: 503 }))
  await assert.rejects(searchPlaces('Station'), /unavailable/)
})
