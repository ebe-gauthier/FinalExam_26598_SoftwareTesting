<template>
  <div class="container" style="padding-top: 40px; padding-bottom: 60px; max-width: 900px;">
    <h1 class="page-title">{{ t('cart') }}</h1>

    <div v-if="cart.items.length === 0" class="empty-state">
      <div class="icon">🛒</div><p>Your cart is empty.</p>
      <RouterLink to="/events" class="btn btn-primary" style="margin-top: 16px;">{{ t('browse') }}</RouterLink>
    </div>

    <template v-else>
      <div class="card table-wrap">
        <table class="data">
          <thead><tr><th>Event</th><th>Ticket</th><th>Qty</th><th>Price</th><th></th></tr></thead>
          <tbody>
            <tr v-for="i in cart.items" :key="i.ticketTypeId">
              <td>{{ i.eventTitle }}</td>
              <td>{{ i.typeName }}</td>
              <td><input type="number" min="1" :max="i.limit" :value="i.quantity" @change="change(i, $event.target.value)" :aria-label="`Quantity for ${i.typeName}`" style="width: 64px; padding: 6px; border-radius: 6px; background: var(--surface-2); color: var(--text); border: 1px solid var(--border);" /></td>
              <td>{{ money(i.unitPrice, i.currency) }}</td>
              <td><button class="btn btn-outline btn-sm" @click="cart.remove(i.ticketTypeId); refresh()">Remove</button></td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="form-grid" style="margin-top: 20px;">
        <div class="form-group">
          <label for="promo">{{ t('promoCode') }}</label>
          <div class="row"><input id="promo" v-model="promo" placeholder="e.g. WELCOME10" style="flex: 1;" /><button class="btn btn-outline" @click="refresh">{{ t('apply') }}</button></div>
        </div>
        <div class="form-group">
          <label for="cur">{{ t('currency') }}</label>
          <select id="cur" v-model="currency" @change="refresh"><option v-for="c in currencies" :key="c">{{ c }}</option></select>
        </div>
      </div>

      <div v-if="error" class="error-msg" style="margin-top: 14px;" role="alert">{{ error }}</div>

      <div v-if="quote" class="card" style="padding: 20px; margin-top: 20px;">
        <div class="row between"><span>{{ t('subtotal') }}</span><span>{{ money(quote.subtotal, quote.currency) }}</span></div>
        <div v-if="Number(quote.discount) > 0" class="row between" style="color: var(--success);"><span>{{ t('discount') }} ({{ quote.promoCode }})</span><span>- {{ money(quote.discount, quote.currency) }}</span></div>
        <div class="row between"><span>{{ t('platformFee') }}</span><span>{{ money(quote.platformFee, quote.currency) }}</span></div>
        <hr style="border-color: var(--border); margin: 12px 0;" />
        <div class="row between" style="font-weight: 800; font-size: 1.15rem;"><span>{{ t('total') }}</span><span>{{ money(quote.total, quote.currency) }}</span></div>
        <div v-if="quote.chargeCurrency !== quote.currency" class="row between muted small"><span>You will be charged</span><span>{{ money(quote.chargeAmount, quote.chargeCurrency) }}</span></div>
        <p class="muted small" style="margin-top: 8px;">The platform fee is non-refundable unless the organizer cancels the event.</p>
      </div>

      <div class="row" style="margin-top: 20px; justify-content: flex-end;">
        <button class="btn btn-outline" @click="cart.clear(); quote = null">Clear cart</button>
        <button class="btn btn-primary" :disabled="!quote" @click="goCheckout">{{ t('checkout') }} →</button>
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useCartStore } from '../store/cart.js'
import { checkoutApi, userApi, errMsg } from '../api/index.js'
import { money, useI18n } from '../i18n.js'

const cart = useCartStore()
const router = useRouter()
const { t } = useI18n()
const promo = ref(sessionStorage.getItem('promo') || '')
const currency = ref(sessionStorage.getItem('currency') || cart.items[0]?.currency || 'USD')
const currencies = ref(['USD'])
const quote = ref(null)
const error = ref('')

function change(i, v) { cart.setQuantity(i.ticketTypeId, parseInt(v) || 1); refresh() }

async function refresh() {
  error.value = ''
  if (cart.items.length === 0) { quote.value = null; return }
  try {
    const res = await checkoutApi.quote({ lines: cart.lines, promoCode: promo.value || null, currency: currency.value })
    quote.value = res.data
    sessionStorage.setItem('promo', promo.value || '')
    sessionStorage.setItem('currency', currency.value)
  } catch (e) { quote.value = null; error.value = errMsg(e) }
}

function goCheckout() { router.push('/checkout') }

onMounted(async () => {
  try { currencies.value = Object.keys((await userApi.rates()).data) } catch { /* keep default */ }
  refresh()
})
</script>
