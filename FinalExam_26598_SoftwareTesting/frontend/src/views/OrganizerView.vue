<template>
  <div class="container" style="padding-top: 40px; padding-bottom: 60px;">
    <div class="row between">
      <div><h1 class="page-title">Organizer dashboard</h1>
        <p class="page-subtitle">Create events, manage tickets and see sales.
          <span v-if="auth.isOrganizer && !auth.user.organizerVerified" class="badge badge-warning">Awaiting admin verification - you cannot publish yet</span></p></div>
      <div class="row">
        <RouterLink to="/organizer/finance" class="btn btn-outline">Payouts &amp; finance</RouterLink>
        <button class="btn btn-primary" @click="openForm()">+ New event</button>
      </div>
    </div>

    <div v-if="msg" class="success-msg" style="margin-bottom: 12px;" role="status">{{ msg }}</div>
    <div v-if="error" class="error-msg" style="margin-bottom: 12px;" role="alert">{{ error }}</div>

    <form v-if="showForm" class="card stack" style="padding: 22px; margin-bottom: 24px;" @submit.prevent="save" novalidate>
      <h2>{{ editId ? 'Edit event' : 'New event' }}</h2>
      <div class="form-grid">
        <div class="form-group"><label for="t">Title</label><input id="t" v-model="f.title" /><span class="field-error">{{ fe.title }}</span></div>
        <div class="form-group"><label for="c">Category</label>
          <select id="c" v-model="f.category"><option v-for="c in cats" :key="c">{{ c }}</option></select><span class="field-error">{{ fe.category }}</span></div>
        <div class="form-group"><label for="v">Venue</label><input id="v" v-model="f.venue" /><span class="field-error">{{ fe.venue }}</span></div>
        <div class="form-group"><label for="l">Location (city)</label><input id="l" v-model="f.location" /><span class="field-error">{{ fe.location }}</span></div>
        <div class="form-group"><label for="s">Start</label><input id="s" type="datetime-local" v-model="f.start" /><span class="field-error">{{ fe.startTime }}</span></div>
        <div class="form-group"><label for="e">End</label><input id="e" type="datetime-local" v-model="f.end" /></div>
        <div class="form-group"><label for="cap">Capacity</label><input id="cap" type="number" min="1" v-model.number="f.capacity" /><span class="field-error">{{ fe.capacity }}</span></div>
        <div class="form-group"><label for="cur">Currency</label><select id="cur" v-model="f.currency"><option v-for="c in currencies" :key="c">{{ c }}</option></select></div>
        <div class="form-group"><label for="rw">Refund window (hours before start)</label><input id="rw" type="number" min="0" v-model.number="f.refundWindowHours" /></div>
        <div class="form-group"><label for="img">Image URL</label><input id="img" v-model="f.imageUrl" /></div>
        <template v-if="!editId">
          <div class="form-group"><label for="rec">Repeat</label><select id="rec" v-model="f.recurrence"><option value="NONE">Does not repeat</option><option value="DAILY">Daily</option><option value="WEEKLY">Weekly</option></select></div>
          <div v-if="f.recurrence !== 'NONE'" class="form-group"><label for="oc">Occurrences</label><input id="oc" type="number" min="2" max="52" v-model.number="f.occurrences" /></div>
        </template>
      </div>
      <div class="form-group"><label for="d">Description</label><textarea id="d" rows="4" v-model="f.description"></textarea><span class="field-error">{{ fe.description }}</span></div>
      <div class="row"><button class="btn btn-primary">Save as draft</button><button type="button" class="btn btn-outline" @click="showForm = false">Cancel</button></div>
    </form>

    <div v-if="loading" class="loading"><div class="spinner"></div> Loading...</div>
    <div v-else-if="events.length === 0" class="empty-state"><div class="icon">📅</div><p>No events yet. Create your first one.</p></div>
    <div v-else class="card table-wrap">
      <table class="data">
        <thead><tr><th>Event</th><th>Date</th><th>Status</th><th>Tickets left</th><th>Actions</th></tr></thead>
        <tbody>
          <tr v-for="e in events" :key="e.id">
            <td><RouterLink :to="`/organizer/events/${e.id}`" style="color: var(--accent); font-weight: 600;">{{ e.title }}</RouterLink><div class="muted small">{{ e.venue }}, {{ e.location }}</div></td>
            <td>{{ formatDateTime(e.startTime) }}</td>
            <td><span class="badge" :class="badge(e.status)">{{ e.status }}</span></td>
            <td>{{ e.ticketsAvailable }} / {{ e.capacity }}</td>
            <td><div class="row">
              <button class="btn btn-outline btn-sm" @click="openForm(e)" :disabled="e.status === 'CANCELLED'">Edit</button>
              <button v-if="e.status !== 'PUBLISHED'" class="btn btn-success btn-sm" @click="act('publish', e)" :disabled="['CANCELLED','SUSPENDED'].includes(e.status)">Publish</button>
              <button v-else class="btn btn-outline btn-sm" @click="act('unpublish', e)">Unpublish</button>
              <button class="btn btn-danger btn-sm" @click="act('cancel', e)" :disabled="e.status === 'CANCELLED'">Cancel</button>
            </div></td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useAuthStore } from '../store/auth.js'
import { eventApi, userApi, errMsg, fieldErrors } from '../api/index.js'
import { formatDateTime } from '../i18n.js'

const auth = useAuthStore()
const cats = ['Conference', 'Concert', 'Workshop', 'Sports', 'Tech', 'Art', 'Social', 'Career']
const events = ref([])
const currencies = ref(['USD'])
const loading = ref(true)
const showForm = ref(false)
const editId = ref(null)
const msg = ref('')
const error = ref('')
const fe = ref({})
const blank = () => ({ title: '', description: '', category: 'Conference', venue: '', location: '', start: '', end: '', capacity: 100, currency: 'USD', refundWindowHours: 48, imageUrl: '', recurrence: 'NONE', occurrences: 4 })
const f = ref(blank())
const badge = (s) => ({ PUBLISHED: 'badge-success', DRAFT: 'badge-warning', CANCELLED: 'badge-danger', SUSPENDED: 'badge-danger' }[s] || 'badge-accent')
const local = (iso) => { if (!iso) return ''; const d = new Date(iso); d.setMinutes(d.getMinutes() - d.getTimezoneOffset()); return d.toISOString().slice(0, 16) }

async function load() {
  loading.value = true
  try { events.value = (await eventApi.mine()).data } catch (e) { error.value = errMsg(e) } finally { loading.value = false }
}
function openForm(e) {
  fe.value = {}; error.value = ''
  editId.value = e?.id || null
  f.value = e ? { ...blank(), ...e, start: local(e.startTime), end: local(e.endTime) } : blank()
  showForm.value = true
}
async function save() {
  fe.value = {}; error.value = ''; msg.value = ''
  const body = {
    title: f.value.title, description: f.value.description, category: f.value.category, venue: f.value.venue, location: f.value.location,
    startTime: f.value.start ? new Date(f.value.start).toISOString() : null, endTime: f.value.end ? new Date(f.value.end).toISOString() : null,
    imageUrl: f.value.imageUrl, capacity: f.value.capacity, currency: f.value.currency, refundWindowHours: f.value.refundWindowHours,
    recurrence: f.value.recurrence, occurrences: f.value.occurrences
  }
  try {
    if (editId.value) await eventApi.update(editId.value, body); else await eventApi.create(body)
    msg.value = editId.value ? 'Event updated.' : 'Event saved as draft. Add ticket types, then publish.'
    showForm.value = false
    await load()
  } catch (e) { fe.value = fieldErrors(e); error.value = errMsg(e) }
}
async function act(action, e) {
  msg.value = ''; error.value = ''
  if (action === 'cancel' && !confirm(`Cancel "${e.title}"? All attendees are notified and refunded in full.`)) return
  try { await eventApi[action](e.id); msg.value = `Event ${action === 'cancel' ? 'cancelled' : action + 'ed'}.`; await load() } catch (err) { error.value = errMsg(err) }
}
onMounted(async () => {
  try { currencies.value = Object.keys((await userApi.rates()).data) } catch { /* default */ }
  load()
})
</script>
