<template>
  <div class="container" style="padding-top: 40px; padding-bottom: 60px;">
    <h1 class="page-title">Admin console</h1>
    <p class="page-subtitle">Users, moderation, analytics, audit log and payouts.</p>
    <div v-if="msg" class="success-msg" style="margin-bottom: 12px;" role="status">{{ msg }}</div>
    <div v-if="error" class="error-msg" style="margin-bottom: 12px;" role="alert">{{ error }}</div>

    <div class="tabs"><button v-for="t in tabs" :key="t" class="tab" :class="{ active: tab === t }" @click="tab = t">{{ t }}</button></div>

    <div v-if="tab === 'Analytics' && an">
      <div class="stats">
        <div class="stat"><div class="value">{{ an.commission }}</div><div class="label">Platform commission</div></div>
        <div class="stat"><div class="value">{{ an.activeEvents }}</div><div class="label">Active events</div></div>
        <div class="stat"><div class="value">{{ an.totalUsers }}</div><div class="label">Users</div></div>
        <div class="stat"><div class="value">{{ an.ticketsSold }}</div><div class="label">Tickets sold</div></div>
        <div class="stat"><div class="value">{{ an.grossTicketSales }}</div><div class="label">Gross ticket sales</div></div>
      </div>
      <h2 style="margin-bottom: 10px;">New users, last 30 days</h2>
      <div class="card" style="padding: 16px;">
        <svg :viewBox="`0 0 ${growth.length * 20} 80`" style="width: 100%; height: 120px;" role="img" aria-label="New users per day">
          <rect v-for="(g, i) in growth" :key="g[0]" :x="i * 20 + 3" :y="78 - barH(g[1])" width="14" :height="barH(g[1])" fill="var(--accent)"><title>{{ g[0] }}: {{ g[1] }}</title></rect>
        </svg>
      </div>
      <p class="muted small" style="margin-top: 8px;">{{ an.note }}</p>
    </div>

    <div v-if="tab === 'Users'">
      <form class="card row" style="padding: 14px; margin-bottom: 16px;" @submit.prevent="createUser">
        <input v-model="nu.name" placeholder="Name" required class="inp" aria-label="Name" />
        <input v-model="nu.email" type="email" placeholder="Email" required class="inp" aria-label="Email" />
        <input v-model="nu.password" type="password" placeholder="Password (min 8)" required class="inp" aria-label="Password" />
        <select v-model="nu.role" class="inp" aria-label="Role"><option>STAFF</option><option>ORGANIZER</option><option>ADMIN</option><option>ATTENDEE</option></select>
        <button class="btn btn-primary btn-sm">Create user</button>
      </form>
      <div class="card table-wrap"><table class="data"><thead><tr><th>Name</th><th>Contact</th><th>Role</th><th>Status</th><th>Actions</th></tr></thead>
        <tbody><tr v-for="u in users" :key="u.id">
          <td>{{ u.name }}</td><td>{{ u.email || u.phone }}</td>
          <td><select :value="u.role" @change="setRole(u, $event.target.value)" class="inp" :aria-label="`Role of ${u.name}`"><option v-for="r in roles" :key="r">{{ r }}</option></select>
            <span v-if="u.role === 'ORGANIZER'" class="badge" :class="u.organizerVerified ? 'badge-success' : 'badge-warning'">{{ u.organizerVerified ? 'verified' : 'unverified' }}</span></td>
          <td><span class="badge" :class="u.status === 'ACTIVE' ? 'badge-success' : 'badge-danger'">{{ u.status }}</span></td>
          <td><div class="row">
            <button v-if="u.role === 'ORGANIZER' && !u.organizerVerified" class="btn btn-success btn-sm" @click="run(() => adminApi.verifyOrganizer(u.id), 'Organizer verified')">Verify</button>
            <button v-if="u.status === 'ACTIVE'" class="btn btn-outline btn-sm" @click="run(() => adminApi.suspend(u.id), 'User suspended')">Suspend</button>
            <button v-else class="btn btn-outline btn-sm" @click="run(() => adminApi.activate(u.id), 'User activated')">Activate</button>
            <button class="btn btn-danger btn-sm" @click="remove(u)">Delete</button></div></td></tr></tbody></table></div>
    </div>

    <div v-if="tab === 'Events'" class="card table-wrap"><table class="data"><thead><tr><th>Event</th><th>Organizer</th><th>Date</th><th>Status</th><th></th></tr></thead>
      <tbody><tr v-for="e in events" :key="e.id"><td>{{ e.title }}</td><td>{{ e.organizerName }}</td><td>{{ formatDateTime(e.startTime) }}</td><td>{{ e.status }}</td>
        <td><button v-if="e.status !== 'SUSPENDED'" class="btn btn-danger btn-sm" @click="run(() => adminApi.suspendEvent(e.id), 'Event suspended')">Suspend</button>
          <button v-else class="btn btn-outline btn-sm" @click="run(() => adminApi.unsuspendEvent(e.id), 'Event restored (unpublished)')">Restore</button></td></tr></tbody></table></div>

    <div v-if="tab === 'Audit log'" class="card table-wrap"><table class="data"><thead><tr><th>Time</th><th>Actor</th><th>Action</th><th>Detail</th><th>IP</th><th>OK</th></tr></thead>
      <tbody><tr v-for="a in logs" :key="a.id"><td>{{ formatDateTime(a.at) }}</td><td>{{ a.actor }}</td><td>{{ a.action }}</td><td class="small">{{ a.detail }}</td><td class="small">{{ a.ip }}</td><td>{{ a.success ? '✓' : '✗' }}</td></tr></tbody></table></div>

    <div v-if="tab === 'Payouts'" class="card" style="padding: 20px;">
      <p class="muted" style="margin-bottom: 12px;">Creates payouts for every event that has ended and whose refund window has closed. This also runs automatically every hour.</p>
      <button class="btn btn-primary" @click="runPayouts">Run payouts now</button>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { adminApi, errMsg } from '../api/index.js'
import { formatDateTime } from '../i18n.js'

const tabs = ['Analytics', 'Users', 'Events', 'Audit log', 'Payouts']
const roles = ['ATTENDEE', 'ORGANIZER', 'STAFF', 'ADMIN']
const tab = ref('Analytics')
const an = ref(null); const users = ref([]); const events = ref([]); const logs = ref([])
const msg = ref(''); const error = ref('')
const nu = ref({ name: '', email: '', password: '', role: 'STAFF' })

const growth = computed(() => Object.entries(an.value?.userGrowth || {}))
const barH = (n) => Math.min(76, 4 + n * 12)

async function load(t) {
  error.value = ''
  try {
    if (t === 'Analytics') an.value = (await adminApi.analytics()).data
    if (t === 'Users') users.value = (await adminApi.users()).data
    if (t === 'Events') events.value = (await adminApi.events()).data
    if (t === 'Audit log') logs.value = (await adminApi.auditLogs()).data
  } catch (e) { error.value = errMsg(e) }
}
watch(tab, load)
onMounted(() => load('Analytics'))

async function run(fn, ok) {
  msg.value = ''; error.value = ''
  try { await fn(); msg.value = ok; await load(tab.value) } catch (e) { error.value = errMsg(e) }
}
const setRole = (u, r) => run(() => adminApi.setRole(u.id, r), 'Role updated')
const createUser = () => run(async () => { await adminApi.createUser(nu.value); nu.value = { name: '', email: '', password: '', role: 'STAFF' } }, 'User created')
function remove(u) { if (confirm(`Delete ${u.name}? Their personal data is erased; transaction records are kept anonymised.`)) run(() => adminApi.deleteUser(u.id), 'User deleted') }
async function runPayouts() { try { const r = (await adminApi.runPayouts()).data; msg.value = `${r.length} payout(s) created.` } catch (e) { error.value = errMsg(e) } }
</script>

<style scoped>
.inp { background: var(--surface-2); color: var(--text); border: 1px solid var(--border); border-radius: 6px; padding: 7px 9px; font-size: 0.85rem; }
</style>
