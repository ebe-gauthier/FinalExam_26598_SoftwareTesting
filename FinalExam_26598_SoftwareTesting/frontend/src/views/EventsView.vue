<template>
  <div class="container" style="padding-top: 40px; padding-bottom: 60px;">
    <h1 class="page-title">{{ t('browse') }}</h1>
    <p class="page-subtitle">Search and filter by category, date, location and price.</p>

    <form class="card filters" role="search" @submit.prevent="load">
      <div class="form-grid">
        <div class="form-group"><label for="q">{{ t('search') }}</label><input id="q" v-model="f.q" placeholder="Title, venue…" /></div>
        <div class="form-group">
          <label for="cat">{{ t('category') }}</label>
          <select id="cat" v-model="f.category">
            <option value="">{{ t('all') }}</option>
            <option v-for="c in categories" :key="c">{{ c }}</option>
          </select>
        </div>
        <div class="form-group"><label for="loc">{{ t('location') }}</label><input id="loc" v-model="f.location" placeholder="City" /></div>
        <div class="form-group"><label for="from">{{ t('from') }}</label><input id="from" type="date" v-model="f.from" /></div>
        <div class="form-group"><label for="to">{{ t('to') }}</label><input id="to" type="date" v-model="f.to" /></div>
        <div class="form-group"><label for="minp">{{ t('minPrice') }}</label><input id="minp" type="number" min="0" step="0.01" v-model="f.minPrice" /></div>
        <div class="form-group"><label for="maxp">{{ t('maxPrice') }}</label><input id="maxp" type="number" min="0" step="0.01" v-model="f.maxPrice" /></div>
      </div>
      <div class="row" style="margin-top: 14px;">
        <button class="btn btn-primary" type="submit">{{ t('search') }}</button>
        <button class="btn btn-outline" type="button" @click="reset">Reset</button>
      </div>
    </form>

    <div v-if="error" class="error-msg" role="alert">{{ error }}</div>
    <div v-if="loading" class="loading"><div class="spinner"></div> Loading...</div>
    <div v-else-if="events.length === 0" class="empty-state"><div class="icon">🔍</div><p>{{ t('noResults') }}</p></div>
    <div v-else class="grid-3" style="margin-top: 24px;"><EventCard v-for="e in events" :key="e.id" :event="e" /></div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { eventApi, errMsg } from '../api/index.js'
import EventCard from '../components/EventCard.vue'
import { useI18n } from '../i18n.js'

const { t } = useI18n()
const categories = ['Conference', 'Concert', 'Workshop', 'Sports', 'Tech', 'Art', 'Social', 'Career']
const blank = () => ({ q: '', category: '', location: '', from: '', to: '', minPrice: '', maxPrice: '' })
const f = ref(blank())
const events = ref([])
const loading = ref(false)
const error = ref('')

async function load() {
  loading.value = true
  error.value = ''
  const p = {}
  for (const [k, v] of Object.entries(f.value)) if (v !== '' && v !== null) p[k] = v
  if (p.from) p.from = new Date(p.from + 'T00:00:00').toISOString()
  if (p.to) p.to = new Date(p.to + 'T23:59:59').toISOString()
  try { events.value = (await eventApi.search(p)).data } catch (e) { error.value = errMsg(e) } finally { loading.value = false }
}
function reset() { f.value = blank(); load() }
onMounted(load)
</script>

<style scoped>
.filters { padding: 20px; }
</style>
