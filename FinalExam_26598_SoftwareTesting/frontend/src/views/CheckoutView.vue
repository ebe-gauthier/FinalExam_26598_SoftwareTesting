<template>
  <div class="container" style="padding-top: 40px; padding-bottom: 60px; max-width: 760px;">
    <h1 class="page-title">{{ t('checkout') }}</h1>
    <div class="steps" aria-label="Checkout steps">
      <div class="step" :class="cls(1)">1. Review</div>
      <div class="step" :class="cls(2)">2. Payment</div>
      <div class="step" :class="cls(3)">3. Confirmation</div>
    </div>

    <div v-if="error" class="error-msg" style="margin-bottom: 16px;" role="alert">{{ error }}</div>

    <!-- Step 1: review and hold -->
    <div v-if="step === 1">
      <div v-if="cart.items.length === 0" class="empty-state"><p>Your cart is empty.</p><RouterLink to="/events" class="btn btn-primary" style="margin-top: 12px;">{{ t('browse') }}</RouterLink></div>
      <template v-else>
        <div class="card" style="padding: 20px;">
          <div v-for="i in cart.items" :key="i.ticketTypeId" class="row between" style="padding: 6px 0;">
            <span>{{ i.quantity }} × {{ i.typeName }} — {{ i.eventTitle }}</span><span>{{ money(i.unitPrice * i.quantity, i.currency) }}</span>
          </div>
          <hr style="border-color: var(--border); margin: 12px 0;" />
          <div v-if="quote" class="row between" style="font-weight: 800;"><span>{{ t('total') }}</span>
            <span>{{ money(quote.chargeAmount, quote.chargeCurrency) }}</span></div>
          <p class="muted small" style="margin-top: 8px;">Continuing holds your tickets for {{ holdMinutes }} minutes while you pay.</p>
        </div>
        <div class="row" style="margin-top: 20px; justify-content: space-between;">
          <RouterLink to="/cart" class="btn btn-outline">← Cart</RouterLink>
          <button class="btn btn-primary" :disabled="busy || !quote" @click="reserve">{{ busy ? 'Holding tickets…' : 'Hold tickets and continue →' }}</button>
        </div>
      </template>
    </div>

    <!-- Step 2: payment -->
    <div v-if="step === 2">
      <div class="card" style="padding: 14px 20px; margin-bottom: 16px;" role="timer">
        Tickets held for <strong :style="{ color: remaining < 60 ? 'var(--danger)' : 'var(--warning)' }">{{ mmss }}</strong>
      </div>
      <form class="card stack" style="padding: 22px;" @submit.prevent="pay">
        <div class="form-group">
          <label for="method">Payment method</label>
          <select id="method" v-model="method">
            <option value="CARD">Card</option><option value="MOBILE_MONEY">Mobile money</option><option value="PAYPAL">PayPal</option>
          </select>
        </div>
        <template v-if="method === 'CARD'">
          <div class="form-group"><label for="cn">Card number</label><input id="cn" v-model="card.number" inputmode="numeric" autocomplete="cc-number" placeholder="4242 4242 4242 4242" required /></div>
          <div class="form-grid">
            <div class="form-group"><label for="ce">Expiry</label><input id="ce" v-model="card.expiry" placeholder="MM/YY" autocomplete="cc-exp" required /></div>
            <div class="form-group"><label for="cc">CVC</label><input id="cc" v-model="card.cvc" inputmode="numeric" autocomplete="cc-csc" required /></div>
          </div>
        </template>
        <div v-else-if="method === 'MOBILE_MONEY'" class="form-group"><label for="mm">Mobile money number</label><input id="mm" v-model="phone" inputmode="tel" required /></div>
        <p v-else class="muted small">You will approve the payment in PayPal (sandbox).</p>

        <p class="muted small">
          🔒 Card details are converted to a secure token in your browser; the server and database never receive or store them.
          Test cards: 4242… succeeds, 4000 0000 0000 0002 is declined, 4000 0000 0000 9995 has insufficient funds.
        </p>
        <div class="row" style="justify-content: space-between;">
          <button type="button" class="btn btn-outline" @click="cancel">Cancel</button>
          <button class="btn btn-primary" :disabled="busy">{{ busy ? 'Processing…' : t('pay') + ' ' + (quote ? money(quote.chargeAmount, quote.chargeCurrency) : '') }}</button>
        </div>
      </form>
    </div>

    <!-- Step 3: confirmation -->
    <div v-if="step === 3 && result">
      <div class="success-msg" role="status">Payment successful. Your order {{ result.order.id }} is confirmed and a confirmation was sent to you.</div>
      <div class="stack" style="margin-top: 20px;">
        <div v-for="tk in result.tickets" :key="tk.id" class="card row" style="padding: 16px;">
          <QrCode :value="tk.qrPayload" :label="tk.id" />
          <div><div style="font-weight: 700;">{{ tk.eventTitle }}</div><div class="muted small">{{ tk.ticketTypeName }} · {{ tk.ownerName }}</div></div>
        </div>
      </div>
      <div class="row" style="margin-top: 20px;"><RouterLink to="/tickets" class="btn btn-primary">Go to my tickets</RouterLink></div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useCartStore } from '../store/cart.js'
import { checkoutApi, errMsg } from '../api/index.js'
import { money, useI18n } from '../i18n.js'
import QrCode from '../components/QrCode.vue'

const cart = useCartStore()
const { t } = useI18n()
const step = ref(1)
const busy = ref(false)
const error = ref('')
const quote = ref(null)
const reservation = ref(null)
const result = ref(null)
const method = ref('CARD')
const card = ref({ number: '', expiry: '', cvc: '' })
const phone = ref('')
const remaining = ref(0)
const holdMinutes = 10
let timer = null

const promo = sessionStorage.getItem('promo') || null
const currency = sessionStorage.getItem('currency') || cart.items[0]?.currency || 'USD'

const mmss = computed(() => `${String(Math.floor(remaining.value / 60)).padStart(2, '0')}:${String(remaining.value % 60).padStart(2, '0')}`)
const cls = (n) => ({ active: step.value === n, done: step.value > n })

onMounted(async () => {
  if (cart.items.length === 0) return
  try { quote.value = (await checkoutApi.quote({ lines: cart.lines, promoCode: promo, currency })).data } catch (e) { error.value = errMsg(e) }
})
onBeforeUnmount(() => clearInterval(timer))

async function reserve() {
  busy.value = true; error.value = ''
  try {
    reservation.value = (await checkoutApi.reserve(cart.lines)).data
    step.value = 2
    tick()
    timer = setInterval(tick, 1000)
  } catch (e) { error.value = errMsg(e) } finally { busy.value = false }
}

function tick() {
  remaining.value = Math.max(0, Math.floor((new Date(reservation.value.expiresAt) - Date.now()) / 1000))
  if (remaining.value === 0) {
    clearInterval(timer)
    error.value = 'Your reservation expired and the tickets were released. Please start again.'
    step.value = 1
    reservation.value = null
  }
}

/** Mock tokenizer. In production this is the gateway's JS SDK (Stripe Elements, PayPal button, etc.). */
function tokenize() {
  if (method.value === 'PAYPAL') return 'tok_paypal'
  if (method.value === 'MOBILE_MONEY') return 'tok_momo'
  const n = card.value.number.replace(/\s|-/g, '')
  if (!/^\d{13,19}$/.test(n)) throw new Error('Enter a valid card number')
  if (n.endsWith('0002')) return 'tok_declined'
  if (n.endsWith('9995')) return 'tok_insufficient'
  return 'tok_visa'
}

async function pay() {
  busy.value = true; error.value = ''
  try {
    const token = tokenize()
    card.value = { number: '', expiry: '', cvc: '' } // raw card data is discarded immediately
    const res = await checkoutApi.pay({
      reservationId: reservation.value.id, promoCode: promo, paymentMethod: method.value, paymentToken: token, currency
    })
    clearInterval(timer)
    result.value = res.data
    cart.clear()
    sessionStorage.removeItem('promo')
    step.value = 3
  } catch (e) {
    error.value = e.response ? errMsg(e) : e.message
    if (e.response?.status === 402 || e.response?.status === 410) { clearInterval(timer); reservation.value = null; step.value = 1 }
  } finally { busy.value = false }
}

async function cancel() {
  clearInterval(timer)
  if (reservation.value) { try { await checkoutApi.release(reservation.value.id) } catch { /* already released */ } }
  reservation.value = null
  step.value = 1
}
</script>
