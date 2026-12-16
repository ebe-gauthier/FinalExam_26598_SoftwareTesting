<template>
  <RouterLink :to="`/events/${event.id}`" class="event-card">
    <div class="event-header">
      <div class="category-icon" aria-hidden="true">{{ categoryIcon }}</div>
      <span class="badge badge-accent">{{ event.category }}</span>
    </div>
    <div class="event-body">
      <h3 class="event-title">{{ event.title }}</h3>
      <p class="event-desc">{{ (event.description || '').slice(0, 100) }}{{ (event.description || '').length > 100 ? '…' : '' }}</p>
    </div>
    <div class="event-footer">
      <div class="event-meta">
        <span>📍 {{ event.venue }}, {{ event.location }}</span>
        <span>📅 {{ formatDateTime(event.startTime) }}</span>
      </div>
      <div class="event-price">
        <span v-if="event.soldOut" class="sold">{{ t('soldOut') }}</span>
        <span v-else-if="event.minPrice !== null && event.minPrice !== undefined">
          {{ Number(event.minPrice) === 0 ? 'Free' : 'from ' + money(event.minPrice, event.currency) }}
        </span>
      </div>
    </div>
  </RouterLink>
</template>

<script setup>
import { computed } from 'vue'
import { money, formatDateTime, useI18n } from '../i18n.js'

const props = defineProps({ event: Object })
const { t } = useI18n()

const icons = { Concert: '🎵', Music: '🎵', Conference: '💼', Workshop: '🛠️', Sports: '⚽', Tech: '💻', Art: '🎨', Social: '🎉', Career: '💼' }
const categoryIcon = computed(() => icons[props.event.category] || '📌')
</script>

<style scoped>
.event-card { display: flex; flex-direction: column; gap: 14px; padding: 22px; background: var(--surface); border: 1px solid var(--border); border-radius: var(--radius-lg); transition: all 0.25s ease; }
.event-card:hover { border-color: var(--accent); transform: translateY(-3px); box-shadow: 0 12px 40px rgba(108,99,255,0.15); }
.event-header { display: flex; align-items: center; justify-content: space-between; }
.category-icon { font-size: 1.8rem; }
.event-title { font-size: 1.1rem; font-weight: 700; margin-bottom: 6px; }
.event-desc { font-size: 0.875rem; color: var(--text-muted); line-height: 1.5; }
.event-footer { display: flex; justify-content: space-between; align-items: flex-end; margin-top: auto; gap: 10px; }
.event-meta { display: flex; flex-direction: column; gap: 4px; font-size: 0.8rem; color: var(--text-muted); }
.event-price { font-size: 0.85rem; font-weight: 700; color: var(--success); white-space: nowrap; }
.event-price .sold { color: var(--danger); }
</style>
