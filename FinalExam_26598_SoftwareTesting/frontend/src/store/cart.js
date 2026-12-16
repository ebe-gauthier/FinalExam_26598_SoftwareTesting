import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

function load() {
  try { return JSON.parse(localStorage.getItem('cart') || '[]') } catch { return [] }
}

/** Cart can hold several ticket types and several events (REQ-12). Stock is only held at checkout. */
export const useCartStore = defineStore('cart', () => {
  const items = ref(load())

  const count = computed(() => items.value.reduce((n, i) => n + i.quantity, 0))

  function persist() {
    try { localStorage.setItem('cart', JSON.stringify(items.value)) } catch { /* ignore */ }
  }

  function add(item) {
    const existing = items.value.find((i) => i.ticketTypeId === item.ticketTypeId)
    if (existing) existing.quantity = Math.min(existing.quantity + item.quantity, item.limit || 99)
    else items.value.push({ ...item })
    persist()
  }

  function setQuantity(ticketTypeId, q) {
    const i = items.value.find((x) => x.ticketTypeId === ticketTypeId)
    if (!i) return
    i.quantity = Math.max(1, Math.min(q, i.limit || 99))
    persist()
  }

  function remove(ticketTypeId) {
    items.value = items.value.filter((i) => i.ticketTypeId !== ticketTypeId)
    persist()
  }

  function clear() {
    items.value = []
    persist()
  }

  const lines = computed(() => items.value.map((i) => ({ ticketTypeId: i.ticketTypeId, quantity: i.quantity })))

  return { items, count, lines, add, setQuantity, remove, clear }
})
