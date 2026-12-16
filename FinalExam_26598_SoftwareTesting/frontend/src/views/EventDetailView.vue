<template>
  <div class="container" style="padding-top: 40px; padding-bottom: 60px;">
    <div v-if="loading" class="loading"><div class="spinner"></div> Loading...</div>
    <div v-else-if="error" class="error-msg" role="alert">{{ error }}</div>
    <template v-else-if="event">
      <RouterLink to="/events" class="muted small">← Back to events</RouterLink>
      <div class="row between" style="margin: 14px 0 6px;">
        <h1 class="page-title" style="margin: 0;">{{ event.title }}</h1>
        <span class="badge badge-accent">{{ event.category }}</span>
      </div>
      <div class="row muted" style="margin-bottom: 18px;">
        <span>📅 {{ formatDateTime(event.startTime) }}</span>
        <span>📍 {{ event.venue }}, {{ event.location }}</span>
        <span>by {{ event.organizerName }}</span>
      </div>
      <div v-if="event.status === 'CANCELLED'" class="error-msg" role="alert">This event has been cancelled. Ticket holders are refunded in full.</div>
      <p style="margin-bottom: 28px; max-width: 760px;">{{ event.description }}</p>

      <h2 style="margin-bottom: 14px;">Tickets</h2>
      <div v-if="types.length === 0" class="muted">No tickets are on sale yet.</div>
      <div class="stack">
        <div v-for="t in types" :key="t.id" class="card" style="padding: 18px 20px;">
          <div class="row between">
            <div>
              <div style="font-weight: 700;">{{ t.name }}</div>
              <div class="muted small">
                Max {{ t.perUserLimit }} per person
                <span v-if="t.groupMinQty"> · Group price {{ money(t.groupPrice, event.currency) }} each for {{ t.groupMinQty }}+</span>
              </div>
              <div v-if="status(t)" class="small" style="color: var(--warning);">{{ status(t) }}</div>
              <div v-else-if="t.available < 10 && t.available > 0" class="small" style="color: var(--warning);">Only {{ t.available }} left</div>
            </div>
            <div class="row">
              <div style="font-weight: 800; font-size: 1.1rem;">{{ Number(t.price) === 0 ? 'Free' : money(t.price, event.currency) }}</div>
              <template v-if="canBuy(t)">
                <label :for="'q' + t.id" class="small muted">Qty</label>
                <input :id="'q' + t.id" type="number" min="1" :max="Math.min(t.perUserLimit, t.available)" v-model.number="qty[t.id]" style="width: 70px; padding: 8px; border-radius: 8px; background: var(--surface-2); color: var(--text); border: 1.5px solid var(--border);" />
                <button class="btn btn-primary btn-sm" @click="addToCart(t)">{{ i.t('addToCart') }}</button>
              </template>
              <span v-else-if="t.available === 0" class="badge badge-danger">{{ i.t('soldOut') }}</span>
            </div>
          </div>
        </div>
      </div>

      <div v-if="msg" class="success-msg" style="margin-top: 16px;" role="status">{{ msg }} <RouterLink to="/cart" style="text-decoration: underline;">View cart</RouterLink></div>
      <div v-if="actionError" class="error-msg" style="margin-top: 16px;" role="alert">{{ actionError }}</div>

      <div v-if="event.soldOut && event.status === 'PUBLISHED'" class="card" style="padding: 18px; margin-top: 20px;">
        <div class="row between">
          <div><strong>This event is sold out.</strong><div class="muted small">Join the waitlist and we will notify you if tickets become available.</div></div>
          <button class="btn btn-outline" @click="joinWaitlist">{{ i.t('joinWaitlist') }}</button>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { eventApi, errMsg } from '../api/index.js'
import { useCartStore } from '../store/cart.js'
import { useAuthStore } from '../store/auth.js'
import { money, formatDateTime, useI18n } from '../i18n.js'

const route = useRoute()
const router = useRouter()
const cart = useCartStore()
const auth = useAuthStore()
const i = useI18n()
const event = ref(null)
const types = ref([])
const qty = ref({})
const loading = ref(true)
const error = ref('')
const msg = ref('')
const actionError = ref('')

onMounted(async () => {
  try {
    const [e, t] = await Promise.all([eventApi.get(route.params.id), eventApi.types(route.params.id)])
    event.value = e.data
    types.value = t.data
    t.data.forEach((x) => (qty.value[x.id] = 1))
  } catch (e) { error.value = errMsg(e, 'Event not found') } finally { loading.value = false }
})

function status(t) {
  const now = Date.now()
  if (t.saleStart && now < new Date(t.saleStart)) return 'Sales open ' + formatDateTime(t.saleStart)
  if (t.saleEnd && now > new Date(t.saleEnd)) return 'Sales closed'
  return ''
}
function canBuy(t) { return event.value.status === 'PUBLISHED' && t.available > 0 && !status(t) }

function addToCart(t) {
  actionError.value = ''
  const q = Math.max(1, Math.min(qty.value[t.id] || 1, t.perUserLimit))
  cart.add({
    ticketTypeId: t.id, eventId: event.value.id, eventTitle: event.value.title, typeName: t.name,
    unitPrice: Number(t.price), currency: event.value.currency, quantity: q, limit: t.perUserLimit
  })
  msg.value = `${q} × ${t.name} added to your cart.`
}

async function joinWaitlist() {
  actionError.value = ''
  if (!auth.isLoggedIn) return router.push({ path: '/login', query: { redirect: route.fullPath } })
  try { await eventApi.joinWaitlist(event.value.id); msg.value = 'You are on the waitlist.' } catch (e) { actionError.value = errMsg(e) }
}
</script>
