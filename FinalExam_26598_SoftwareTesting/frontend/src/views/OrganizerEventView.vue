<template>
  <div class="container" style="padding-top: 40px; padding-bottom: 60px;">
    <RouterLink to="/organizer" class="muted small">← My events</RouterLink>
    <h1 class="page-title" style="margin-top: 10px;">{{ event?.title }}</h1>
    <p class="page-subtitle"><span class="badge badge-accent">{{ event?.status }}</span> {{ event && formatDateTime(event.startTime) }}</p>
    <div v-if="msg" class="success-msg" style="margin-bottom: 12px;" role="status">{{ msg }}</div>
    <div v-if="error" class="error-msg" style="margin-bottom: 12px;" role="alert">{{ error }}</div>

    <div class="tabs" role="tablist">
      <button v-for="t in ['Tickets', 'Sales report', 'Announce']" :key="t" class="tab" :class="{ active: tab === t }" role="tab" @click="tab = t">{{ t }}</button>
    </div>

    <!-- Ticket types (REQ-8) -->
    <div v-if="tab === 'Tickets'">
      <div class="card table-wrap" style="margin-bottom: 20px;">
        <table class="data">
          <thead><tr><th>Name</th><th>Price</th><th>Qty</th><th>Left</th><th>Sale window</th><th>Limit</th><th>Group price</th><th></th></tr></thead>
          <tbody>
            <tr v-for="t in types" :key="t.id">
              <td>{{ t.name }}</td><td>{{ money(t.price, event.currency) }}</td><td>{{ t.quantity }}</td><td>{{ t.available }}</td>
              <td class="small">{{ t.saleStart ? formatDateTime(t.saleStart) : 'now' }} → {{ t.saleEnd ? formatDateTime(t.saleEnd) : 'event start' }}</td>
              <td>{{ t.perUserLimit }}</td><td>{{ t.groupMinQty ? `${t.groupMinQty}+ @ ${money(t.groupPrice, event.currency)}` : '-' }}</td>
              <td><div class="row"><button class="btn btn-outline btn-sm" @click="edit(t)">Edit</button><button class="btn btn-danger btn-sm" @click="del(t)">Delete</button></div></td>
            </tr>
            <tr v-if="types.length === 0"><td colspan="8" class="muted">No ticket types yet.</td></tr>
          </tbody>
        </table>
      </div>
      <form class="card stack" style="padding: 20px;" @submit.prevent="saveType" novalidate>
        <h2>{{ typeId ? 'Edit ticket type' : 'Add ticket type' }}</h2>
        <div class="form-grid">
          <div class="form-group"><label for="tn">Name</label><input id="tn" v-model="tf.name" /><span class="field-error">{{ fe.name }}</span></div>
          <div class="form-group"><label for="tp">Price</label><input id="tp" type="number" min="0" step="0.01" v-model.number="tf.price" /><span class="field-error">{{ fe.price }}</span></div>
          <div class="form-group"><label for="tq">Quantity</label><input id="tq" type="number" min="1" v-model.number="tf.quantity" /><span class="field-error">{{ fe.quantity }}</span></div>
          <div class="form-group"><label for="tl">Per-user limit</label><input id="tl" type="number" min="1" v-model.number="tf.perUserLimit" /></div>
          <div class="form-group"><label for="ss">Sale start</label><input id="ss" type="datetime-local" v-model="tf.saleStart" /></div>
          <div class="form-group"><label for="se">Sale end</label><input id="se" type="datetime-local" v-model="tf.saleEnd" /></div>
          <div class="form-group"><label for="gm">Group min qty</label><input id="gm" type="number" min="2" v-model.number="tf.groupMinQty" /></div>
          <div class="form-group"><label for="gp">Group price</label><input id="gp" type="number" min="0" step="0.01" v-model.number="tf.groupPrice" /></div>
        </div>
        <div class="row"><button class="btn btn-primary">{{ typeId ? 'Save changes' : 'Add ticket type' }}</button>
          <button v-if="typeId" type="button" class="btn btn-outline" @click="resetType">Cancel</button></div>
      </form>
    </div>

    <!-- Report (REQ-26, 27, 28) -->
    <div v-if="tab === 'Sales report' && report">
      <div class="stats">
        <div class="stat"><div class="value">{{ money(report.revenue, report.currency) }}</div><div class="label">Revenue</div></div>
        <div class="stat"><div class="value">{{ report.ticketsSold }}</div><div class="label">Tickets sold</div></div>
        <div class="stat"><div class="value">{{ report.ticketsRemaining }}</div><div class="label">Remaining</div></div>
        <div class="stat"><div class="value">{{ report.ticketsHeld }}</div><div class="label">On hold</div></div>
        <div class="stat"><div class="value">{{ report.checkedIn }} ({{ report.checkInRate }}%)</div><div class="label">Checked in</div></div>
        <div class="stat"><div class="value">{{ money(report.refundedAmount, report.currency) }}</div><div class="label">Refunded</div></div>
      </div>
      <div class="card table-wrap" style="margin-bottom: 16px;">
        <table class="data"><thead><tr><th>Ticket type</th><th>Price</th><th>Quantity</th><th>Sold</th><th>Held</th><th>Remaining</th><th>Revenue</th></tr></thead>
          <tbody><tr v-for="t in report.ticketTypes" :key="t.ticketTypeId"><td>{{ t.name }}</td><td>{{ money(t.price, report.currency) }}</td><td>{{ t.quantity }}</td><td>{{ t.sold }}</td><td>{{ t.held }}</td><td>{{ t.remaining }}</td><td>{{ money(t.revenue, report.currency) }}</td></tr></tbody></table>
      </div>
      <div class="row">
        <button class="btn btn-outline" @click="loadReport">Refresh</button>
        <button class="btn btn-outline" @click="exportFile('csv')">Export CSV</button>
        <button class="btn btn-outline" @click="exportFile('excel')">Export Excel</button>
        <span class="muted small">Generated {{ formatDateTime(report.generatedAt) }}</span>
      </div>
    </div>

    <!-- Announce (REQ-24) -->
    <form v-if="tab === 'Announce'" class="card stack" style="padding: 20px; max-width: 640px;" @submit.prevent="announce">
      <div class="form-group"><label for="as">Subject</label><input id="as" v-model="ann.subject" required /></div>
      <div class="form-group"><label for="am">Message</label><textarea id="am" rows="5" v-model="ann.message" required></textarea></div>
      <div><button class="btn btn-primary">Send to all ticket holders</button></div>
    </form>
  </div>
</template>

<script setup>
import { ref, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { eventApi, errMsg, fieldErrors, downloadBlob } from '../api/index.js'
import { money, formatDateTime } from '../i18n.js'

const route = useRoute()
const id = route.params.id
const event = ref(null)
const types = ref([])
const report = ref(null)
const tab = ref('Tickets')
const msg = ref('')
const error = ref('')
const fe = ref({})
const typeId = ref(null)
const blank = () => ({ name: '', price: 0, quantity: 50, perUserLimit: 4, saleStart: '', saleEnd: '', groupMinQty: null, groupPrice: null })
const tf = ref(blank())
const ann = ref({ subject: '', message: '' })
const local = (iso) => { if (!iso) return ''; const d = new Date(iso); d.setMinutes(d.getMinutes() - d.getTimezoneOffset()); return d.toISOString().slice(0, 16) }

async function loadAll() {
  try {
    event.value = (await eventApi.get(id)).data
    types.value = (await eventApi.types(id)).data
  } catch (e) { error.value = errMsg(e) }
}
async function loadReport() { try { report.value = (await eventApi.report(id)).data } catch (e) { error.value = errMsg(e) } }
watch(tab, (t) => { if (t === 'Sales report') loadReport() })

function edit(t) { typeId.value = t.id; tf.value = { ...t, saleStart: local(t.saleStart), saleEnd: local(t.saleEnd) } }
function resetType() { typeId.value = null; tf.value = blank() }
async function saveType() {
  fe.value = {}; error.value = ''; msg.value = ''
  const body = { ...tf.value, saleStart: tf.value.saleStart ? new Date(tf.value.saleStart).toISOString() : null,
    saleEnd: tf.value.saleEnd ? new Date(tf.value.saleEnd).toISOString() : null,
    groupMinQty: tf.value.groupMinQty || null, groupPrice: tf.value.groupMinQty ? tf.value.groupPrice : null }
  try {
    if (typeId.value) await eventApi.updateType(id, typeId.value, body); else await eventApi.addType(id, body)
    msg.value = 'Ticket type saved.'; resetType(); await loadAll()
  } catch (e) { fe.value = fieldErrors(e); error.value = errMsg(e) }
}
async function del(t) {
  if (!confirm(`Delete ticket type "${t.name}"?`)) return
  try { await eventApi.deleteType(id, t.id); await loadAll() } catch (e) { error.value = errMsg(e) }
}
async function exportFile(format) {
  try { downloadBlob(await eventApi.exportFile(id, format), `event-${id}-report.${format === 'excel' ? 'xls' : 'csv'}`) } catch (e) { error.value = errMsg(e) }
}
async function announce() {
  msg.value = ''; error.value = ''
  try { const r = (await eventApi.announce(id, ann.value)).data; msg.value = `Announcement sent to ${r.recipients} attendee(s).`; ann.value = { subject: '', message: '' } } catch (e) { error.value = errMsg(e) }
}
onMounted(loadAll)
</script>
