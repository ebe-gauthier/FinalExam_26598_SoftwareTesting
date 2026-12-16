<template>
  <div class="container" style="padding-top: 40px; padding-bottom: 60px;">
    <h1 class="page-title">{{ t('myTickets') }}</h1>
    <p class="page-subtitle">Show the QR code at the entrance. Codes are signed and can be rotated if you shared a screenshot.</p>

    <div v-if="msg" class="success-msg" style="margin-bottom: 14px;" role="status">{{ msg }}</div>
    <div v-if="error" class="error-msg" style="margin-bottom: 14px;" role="alert">{{ error }}</div>
    <div v-if="loading" class="loading"><div class="spinner"></div> Loading...</div>
    <div v-else-if="orders.length === 0" class="empty-state"><div class="icon">🎟️</div><p>You have no tickets yet.</p>
      <RouterLink to="/events" class="btn btn-primary" style="margin-top: 16px;">{{ t('browse') }}</RouterLink></div>

    <div v-else class="stack">
      <div v-for="o in orders" :key="o.order.id" class="card" style="padding: 20px;">
        <div class="row between" style="margin-bottom: 14px;">
          <div>
            <div style="font-weight: 700;">Order {{ o.order.id }}</div>
            <div class="muted small">{{ formatDateTime(o.order.createdAt) }} · {{ money(o.order.chargeAmount, o.order.chargeCurrency) }}
              <span v-if="o.order.promoCode"> · promo {{ o.order.promoCode }}</span></div>
          </div>
          <div class="row">
            <span class="badge" :class="o.order.status === 'PAID' ? 'badge-success' : 'badge-warning'">{{ o.order.status }}</span>
            <button v-if="hasValid(o)" class="btn btn-outline btn-sm" @click="refund(o.order)">Request refund</button>
          </div>
        </div>
        <div class="grid-2">
          <div v-for="tk in o.tickets" :key="tk.id" class="ticket card" style="padding: 14px;">
            <div class="row">
              <QrCode v-if="tk.status === 'VALID'" :value="tk.qrPayload" :label="tk.id" />
              <div class="qr-img muted small" v-else style="display:flex;align-items:center;justify-content:center;">{{ tk.status }}</div>
              <div style="flex: 1;">
                <div style="font-weight: 700;">{{ tk.eventTitle }}</div>
                <div class="muted small">{{ tk.ticketTypeName }}</div>
                <div class="muted small">{{ formatDateTime(tk.eventStart) }}</div>
                <span class="badge" :class="badge(tk.status)" style="margin-top: 6px;">{{ tk.status.replace('_', ' ') }}</span>
              </div>
            </div>
            <div v-if="tk.status === 'VALID'" class="row" style="margin-top: 12px;">
              <button class="btn btn-outline btn-sm" @click="pdf(tk)">PDF</button>
              <button class="btn btn-outline btn-sm" @click="wallet(tk, 'apple')">Apple Wallet</button>
              <button class="btn btn-outline btn-sm" @click="wallet(tk, 'google')">Google Wallet</button>
              <button class="btn btn-outline btn-sm" @click="rotate(tk)" title="Generates a new QR code; the old one stops working">Rotate QR</button>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { orderApi, errMsg, downloadBlob } from '../api/index.js'
import { money, formatDateTime, useI18n } from '../i18n.js'
import QrCode from '../components/QrCode.vue'

const { t } = useI18n()
const orders = ref([])
const loading = ref(true)
const msg = ref('')
const error = ref('')

const hasValid = (o) => o.tickets.some((x) => x.status === 'VALID')
const badge = (s) => ({ VALID: 'badge-success', CHECKED_IN: 'badge-accent', REFUNDED: 'badge-danger' }[s] || 'badge-warning')

async function load() {
  loading.value = true
  try { orders.value = (await orderApi.mine()).data } catch (e) { error.value = errMsg(e) } finally { loading.value = false }
}

async function refund(order) {
  msg.value = ''; error.value = ''
  if (!confirm('Refund all unused tickets in this order? The platform fee is non-refundable.')) return
  try { const r = await orderApi.refund(order.id); msg.value = `${r.data.message} Refunded ${money(r.data.refunded, r.data.currency)}.`; await load() } catch (e) { error.value = errMsg(e) }
}

async function rotate(tk) {
  msg.value = ''; error.value = ''
  try { await orderApi.rotate(tk.id); msg.value = 'New QR code generated. The previous code no longer works.'; await load() } catch (e) { error.value = errMsg(e) }
}

async function pdf(tk) {
  try { downloadBlob(await orderApi.pdf(tk.id), `ticket-${tk.id}.pdf`) } catch (e) { error.value = errMsg(e) }
}

async function wallet(tk, platform) {
  try {
    const res = await orderApi.wallet(tk.id, platform)
    downloadBlob({ data: new Blob([JSON.stringify(res.data, null, 2)], { type: 'application/json' }) }, `wallet-${platform}-${tk.id}.json`)
  } catch (e) { error.value = errMsg(e) }
}

onMounted(load)
</script>
