<template>
  <div class="container" style="padding-top: 40px; padding-bottom: 60px; max-width: 800px;">
    <h1 class="page-title">Profile</h1>
    <p class="page-subtitle">{{ auth.user.email || auth.user.phone }} · {{ auth.user.role }}</p>

    <div v-if="msg" class="success-msg" style="margin-bottom: 12px;" role="status">{{ msg }}</div>
    <div v-if="error" class="error-msg" style="margin-bottom: 12px;" role="alert">{{ error }}</div>

    <form class="card stack" style="padding: 22px;" @submit.prevent="save">
      <div class="form-grid">
        <div class="form-group"><label for="n">Name</label><input id="n" v-model="form.name" /></div>
        <div class="form-group"><label for="l">{{ t('language') }}</label>
          <select id="l" v-model="form.language"><option v-for="l in languages" :key="l" :value="l">{{ l.toUpperCase() }}</option></select></div>
        <div class="form-group"><label for="c">Preferred {{ t('currency') }}</label>
          <select id="c" v-model="form.currency"><option v-for="c in currencies" :key="c">{{ c }}</option></select></div>
        <div v-if="auth.isOrganizer" class="form-group"><label for="p">Payout account (bank / mobile money)</label><input id="p" v-model="form.payoutAccount" /></div>
      </div>
      <div v-if="auth.isOrganizer" class="muted small">
        Organizer status: <strong>{{ auth.user.organizerVerified ? 'verified - you can publish events' : 'awaiting admin verification' }}</strong>
      </div>
      <div><button class="btn btn-primary">Save</button></div>
    </form>

    <h2 style="margin: 28px 0 12px;">Recent notifications</h2>
    <div v-if="notes.length === 0" class="muted">None yet.</div>
    <div class="stack">
      <div v-for="n in notes.slice(0, 15)" :key="n.id" class="card" style="padding: 12px 16px;">
        <div class="row between"><strong>{{ n.subject }}</strong><span class="muted small">{{ n.channel }} · {{ n.status }} · {{ formatDateTime(n.createdAt) }}</span></div>
        <div class="muted small">{{ n.body }}</div>
      </div>
    </div>

    <h2 style="margin: 28px 0 12px;">Privacy</h2>
    <div class="card" style="padding: 18px;">
      <p class="muted small" style="margin-bottom: 12px;">You can erase your personal data at any time. Anonymised transaction records are kept for 7 years for tax purposes.</p>
      <button class="btn btn-danger" @click="remove">Delete my account</button>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../store/auth.js'
import { userApi, errMsg } from '../api/index.js'
import { useI18n, formatDateTime } from '../i18n.js'

const auth = useAuthStore()
const router = useRouter()
const { t, languages, setLocale } = useI18n()
const form = ref({ name: auth.user.name, language: auth.user.language, currency: auth.user.currency, payoutAccount: auth.user.payoutAccount || '' })
const currencies = ref(['USD'])
const notes = ref([])
const msg = ref('')
const error = ref('')

onMounted(async () => {
  try { currencies.value = Object.keys((await userApi.rates()).data) } catch { /* default */ }
  try { notes.value = (await userApi.notifications()).data } catch { /* ignore */ }
})

async function save() {
  msg.value = ''; error.value = ''
  try {
    const body = { name: form.value.name, language: form.value.language, currency: form.value.currency }
    if (auth.isOrganizer) body.payoutAccount = form.value.payoutAccount
    auth.updateUser((await userApi.update(body)).data)
    setLocale(form.value.language)
    msg.value = 'Profile saved.'
  } catch (e) { error.value = errMsg(e) }
}

async function remove() {
  if (!confirm('This permanently deletes your personal data and cannot be undone. Continue?')) return
  try { await userApi.remove(); auth.logout(); router.push('/') } catch (e) { error.value = errMsg(e) }
}
</script>
