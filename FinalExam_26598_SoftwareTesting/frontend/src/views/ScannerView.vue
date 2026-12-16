<template>
  <div class="container" style="padding-top: 40px; padding-bottom: 60px; max-width: 760px;">
    <h1 class="page-title">Ticket scanner</h1>
    <p class="page-subtitle">Validate QR tickets at the gate. Works offline with a downloaded manifest and syncs later.</p>
    <div v-if="error" class="error-msg" style="margin-bottom: 12px;" role="alert">{{ error }}</div>

    <div class="card stack" style="padding: 20px;">
      <div class="form-group"><label for="ev">Event</label>
        <select id="ev" v-model="eventId"><option value="" disabled>Choose an event</option><option v-for="e in events" :key="e.id" :value="e.id">{{ e.title }} - {{ formatDateTime(e.startTime) }}</option></select></div>
      <div class="row">
        <label class="row" style="text-transform: none;"><input type="checkbox" v-model="offline" :disabled="!manifestReady" /> Offline mode (scan against cached list)</label>
        <button class="btn btn-outline btn-sm" :disabled="!eventId" @click="downloadManifest">Download manifest</button>
        <span class="muted small">{{ manifestReady ? `${Object.keys(manifest).length} tickets cached` : 'No manifest cached' }}</span>
      </div>
    </div>

    <!-- Result banner (green = valid, red = invalid or duplicate) -->
    <div v-if="result" class="banner" :class="result.result.toLowerCase()" role="status" style="margin-top: 18px;">
      {{ label(result.result) }}
      <div style="font-size: 0.95rem; font-weight: 500; margin-top: 6px;">{{ result.message }}</div>
      <div v-if="result.holder" style="font-size: 0.85rem; font-weight: 500;">{{ result.holder }} · {{ result.ticketType }}</div>
    </div>

    <form class="card stack" style="padding: 20px; margin-top: 18px;" @submit.prevent="scan">
      <div class="form-group"><label for="payload">QR code content</label>
        <input id="payload" ref="payloadInput" v-model="payload" placeholder="Scan or paste: TK.…" autocomplete="off" /></div>
      <div class="muted small">A mobile scanner app or Bluetooth scanner types the code here like a keyboard. Camera capture is handled by the native app.</div>
      <div><button class="btn btn-primary" :disabled="!eventId || !payload">Validate</button></div>
    </form>

    <form class="card stack" style="padding: 20px; margin-top: 18px;" @submit.prevent="manual">
      <h2>Manual check-in</h2>
      <div class="row"><input v-model="query" placeholder="Attendee name or order ID" style="flex: 1; padding: 10px; border-radius: 8px; background: var(--surface-2); color: var(--text); border: 1.5px solid var(--border);" aria-label="Attendee name or order ID" />
        <button class="btn btn-outline" :disabled="!eventId || !query || offline">Search</button></div>
      <div v-for="c in candidates" :key="c.id" class="row between card" style="padding: 10px 14px;">
        <span>{{ c.ownerName }} · {{ c.ticketTypeName }} · {{ c.status }}</span>
        <button class="btn btn-primary btn-sm" @click="pick(c)">Check in</button>
      </div>
    </form>

    <div class="card" style="padding: 20px; margin-top: 18px;" v-if="queue.length || syncResults.length">
      <div class="row between"><h2>Offline queue ({{ queue.length }})</h2><button class="btn btn-primary btn-sm" :disabled="!queue.length" @click="sync">Sync now</button></div>
      <div v-for="(r, i) in syncResults" :key="i" class="small" :style="{ color: r.result === 'VALID' ? 'var(--success)' : 'var(--danger)' }">{{ r.result }} - {{ r.message }}</div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { eventApi, checkInApi, errMsg } from '../api/index.js'
import { useAuthStore } from '../store/auth.js'
import { formatDateTime } from '../i18n.js'

const auth = useAuthStore()
const events = ref([])
const eventId = ref('')
const payload = ref('')
const query = ref('')
const candidates = ref([])
const result = ref(null)
const error = ref('')
const offline = ref(false)
const manifest = ref({})
const queue = ref([])
const syncResults = ref([])
const payloadInput = ref(null)
const manifestReady = computed(() => Object.keys(manifest.value).length > 0)

const label = (r) => ({ VALID: 'VALID', DUPLICATE: 'DUPLICATE', INVALID: 'INVALID', MULTIPLE: 'CHOOSE ONE', CONFLICT: 'CONFLICT' }[r] || r)
const key = (suffix) => `scanner:${eventId.value}:${suffix}`
const read = (k, d) => { try { return JSON.parse(localStorage.getItem(k) || 'null') ?? d } catch { return d } }
const write = (k, v) => { try { localStorage.setItem(k, JSON.stringify(v)) } catch { /* ignore */ } }

onMounted(async () => {
  try {
    // Organizers/admins see their events; staff pick from published upcoming events
    events.value = (auth.isStaff ? (await eventApi.search({})).data : (await eventApi.mine()).data).filter((e) => e.status === 'PUBLISHED')
  } catch (e) { error.value = errMsg(e) }
})

watch(eventId, () => {
  manifest.value = read(key('manifest'), {})
  queue.value = read(key('queue'), [])
  offline.value = false; result.value = null; syncResults.value = []
})

async function downloadManifest() {
  error.value = ''
  try {
    const list = (await checkInApi.manifest(eventId.value)).data
    const m = {}
    list.forEach((t) => (m[t.payloadHash] = t))
    manifest.value = m
    write(key('manifest'), m)
  } catch (e) { error.value = errMsg(e) }
}

async function sha256(text) {
  const d = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(text))
  return btoa(String.fromCharCode(...new Uint8Array(d))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
}

async function scan() {
  error.value = ''
  const code = payload.value.trim()
  try {
    if (offline.value) {
      const entry = manifest.value[await sha256(code)]
      if (!entry) result.value = { result: 'INVALID', message: 'Not in the cached list (invalid, rotated or wrong event)' }
      else if (entry.status !== 'VALID') result.value = { result: entry.status === 'CHECKED_IN' ? 'DUPLICATE' : 'INVALID', message: `Ticket status: ${entry.status}`, holder: entry.holder, ticketType: entry.ticketType }
      else {
        entry.status = 'CHECKED_IN'; write(key('manifest'), manifest.value)
        queue.value.push({ payload: code, scannedAt: new Date().toISOString() }); write(key('queue'), queue.value)
        result.value = { result: 'VALID', message: 'Accepted offline - will sync when online', holder: entry.holder, ticketType: entry.ticketType }
      }
    } else {
      result.value = (await checkInApi.scan(code, eventId.value)).data
    }
  } catch (e) { error.value = errMsg(e) }
  payload.value = ''
  payloadInput.value?.focus()
}

async function manual() {
  error.value = ''; candidates.value = []
  try {
    const r = (await checkInApi.manual({ eventId: eventId.value, query: query.value })).data
    result.value = r.result
    candidates.value = r.candidates || []
  } catch (e) { error.value = errMsg(e) }
}
async function pick(c) {
  try { result.value = (await checkInApi.manual({ eventId: eventId.value, ticketId: c.id })).data.result; candidates.value = [] } catch (e) { error.value = errMsg(e) }
}

async function sync() {
  error.value = ''
  try {
    syncResults.value = (await checkInApi.sync(eventId.value, queue.value)).data
    queue.value = []; write(key('queue'), [])
    offline.value = false
    await downloadManifest()
  } catch (e) { error.value = errMsg(e, 'Sync failed. The queue is kept; try again when online.') }
}
</script>
