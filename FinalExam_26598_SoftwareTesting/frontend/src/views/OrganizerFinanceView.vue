<template>
  <div class="container" style="padding-top: 40px; padding-bottom: 60px;">
    <RouterLink to="/organizer" class="muted small">← Organizer dashboard</RouterLink>
    <h1 class="page-title" style="margin-top: 10px;">Payouts &amp; finance</h1>
    <p class="page-subtitle">Payouts are released after the event ends and its refund window has closed. Add a payout account in your <RouterLink to="/profile" style="color: var(--accent)">profile</RouterLink>.</p>
    <div v-if="error" class="error-msg" style="margin-bottom: 12px;" role="alert">{{ error }}</div>

    <div class="tabs"><button v-for="t in ['Payouts', 'Transactions', 'Promo codes']" :key="t" class="tab" :class="{ active: tab === t }" @click="tab = t">{{ t }}</button></div>

    <div v-if="tab === 'Payouts'" class="card table-wrap">
      <table class="data"><thead><tr><th>Invoice</th><th>Event</th><th>Gross</th><th>Refunds</th><th>Platform commission</th><th>Net payout</th><th>Status</th></tr></thead>
        <tbody>
          <tr v-for="p in payouts" :key="p.id"><td>{{ p.invoiceNumber }}</td><td>{{ p.eventTitle }}</td><td>{{ money(p.grossSales, p.currency) }}</td><td>{{ money(p.refunds, p.currency) }}</td>
            <td>{{ money(p.commission, p.currency) }}</td><td><strong>{{ money(p.netPayout, p.currency) }}</strong></td>
            <td><span class="badge" :class="p.status === 'RELEASED' ? 'badge-success' : 'badge-warning'">{{ p.status }}</span></td></tr>
          <tr v-if="payouts.length === 0"><td colspan="7" class="muted">No payouts yet.</td></tr>
        </tbody></table>
    </div>

    <div v-if="tab === 'Transactions'">
      <div class="row" style="margin-bottom: 12px;"><button class="btn btn-outline" @click="statement('csv')">Download CSV</button><button class="btn btn-outline" @click="statement('excel')">Download Excel</button></div>
      <div class="card table-wrap"><table class="data"><thead><tr><th>Date</th><th>Event</th><th>Ticket</th><th>Amount</th><th>Platform fee</th><th>Status</th></tr></thead>
        <tbody><tr v-for="t in tx" :key="t.ticketId"><td>{{ formatDateTime(t.date) }}</td><td>{{ t.event }}</td><td>{{ t.ticketType }}</td><td>{{ money(t.amount, t.currency) }}</td><td>{{ money(t.platformFee, t.currency) }}</td><td>{{ t.status }}</td></tr>
          <tr v-if="tx.length === 0"><td colspan="6" class="muted">No transactions yet.</td></tr></tbody></table></div>
    </div>

    <div v-if="tab === 'Promo codes'">
      <form class="card stack" style="padding: 20px; margin-bottom: 18px;" @submit.prevent="addPromo">
        <div class="form-grid">
          <div class="form-group"><label for="pc">Code</label><input id="pc" v-model="pf.code" required /></div>
          <div class="form-group"><label for="pp">Percent off</label><input id="pp" type="number" min="1" max="100" v-model.number="pf.percentOff" /></div>
          <div class="form-group"><label for="pa">or amount off</label><input id="pa" type="number" min="0" step="0.01" v-model.number="pf.amountOff" /></div>
          <div class="form-group"><label for="pm">Max uses (0 = unlimited)</label><input id="pm" type="number" min="0" v-model.number="pf.maxUses" /></div>
          <div class="form-group"><label for="pt">Valid until</label><input id="pt" type="datetime-local" v-model="pf.validTo" /></div>
        </div>
        <div><button class="btn btn-primary">Create promo code</button></div>
      </form>
      <div class="card table-wrap"><table class="data"><thead><tr><th>Code</th><th>Discount</th><th>Uses</th><th>Valid until</th><th>Active</th><th></th></tr></thead>
        <tbody><tr v-for="p in promos" :key="p.id"><td>{{ p.code }}</td><td>{{ p.percentOff ? p.percentOff + '%' : p.amountOff }}</td><td>{{ p.uses }}{{ p.maxUses ? ' / ' + p.maxUses : '' }}</td>
          <td>{{ p.validTo ? formatDateTime(p.validTo) : '-' }}</td><td>{{ p.active ? 'Yes' : 'No' }}</td>
          <td><button v-if="p.active" class="btn btn-outline btn-sm" @click="deactivate(p)">Deactivate</button></td></tr></tbody></table></div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { financeApi, promoApi, errMsg, downloadBlob } from '../api/index.js'
import { money, formatDateTime } from '../i18n.js'

const tab = ref('Payouts')
const payouts = ref([]); const tx = ref([]); const promos = ref([])
const error = ref('')
const pf = ref({ code: '', percentOff: null, amountOff: null, maxUses: 0, validTo: '' })

async function load() {
  try {
    payouts.value = (await financeApi.payouts()).data
    tx.value = (await financeApi.transactions()).data
    promos.value = (await promoApi.list()).data
  } catch (e) { error.value = errMsg(e) }
}
async function statement(format) {
  try { downloadBlob(await financeApi.statement(format), `financial-statement.${format === 'excel' ? 'xls' : 'csv'}`) } catch (e) { error.value = errMsg(e) }
}
async function addPromo() {
  error.value = ''
  try {
    await promoApi.create({ code: pf.value.code, percentOff: pf.value.percentOff || null, amountOff: pf.value.percentOff ? null : (pf.value.amountOff || null),
      maxUses: pf.value.maxUses || 0, validTo: pf.value.validTo ? new Date(pf.value.validTo).toISOString() : null })
    pf.value = { code: '', percentOff: null, amountOff: null, maxUses: 0, validTo: '' }
    await load()
  } catch (e) { error.value = errMsg(e) }
}
async function deactivate(p) { try { await promoApi.remove(p.id); await load() } catch (e) { error.value = errMsg(e) } }
onMounted(load)
</script>
