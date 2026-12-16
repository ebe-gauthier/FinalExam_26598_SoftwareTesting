<template>
  <div class="container" style="padding-top: 60px; padding-bottom: 60px;">
    <div style="text-align: center; margin-bottom: 60px;">
      <h1 style="font-size: 2.5rem; margin-bottom: 12px;">{{ t('heroTitle') }}</h1>
      <p class="muted" style="margin-bottom: 28px;">{{ t('heroSub') }}</p>
      <div class="row" style="justify-content: center;">
        <RouterLink to="/events" class="btn btn-primary">{{ t('browse') }}</RouterLink>
        <RouterLink v-if="!auth.isLoggedIn" to="/register" class="btn btn-outline">{{ t('signup') }}</RouterLink>
      </div>
    </div>

    <h2 style="margin-bottom: 20px;">{{ t('upcoming') }}</h2>
    <div v-if="loading" class="loading"><div class="spinner"></div> Loading...</div>
    <div v-else-if="events.length === 0" class="empty-state"><p>No events yet.</p></div>
    <div v-else class="grid-3">
      <EventCard v-for="e in events" :key="e.id" :event="e" />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useAuthStore } from '../store/auth.js'
import { eventApi } from '../api/index.js'
import EventCard from '../components/EventCard.vue'
import { useI18n } from '../i18n.js'

const auth = useAuthStore()
const { t } = useI18n()
const events = ref([])
const loading = ref(true)

onMounted(async () => {
  try { events.value = (await eventApi.search({})).data.slice(0, 6) } finally { loading.value = false }
})
</script>
