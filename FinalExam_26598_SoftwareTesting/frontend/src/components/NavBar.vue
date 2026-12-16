<template>
  <nav class="navbar" aria-label="Main navigation">
    <div class="nav-inner container">
      <RouterLink to="/" class="logo"><span class="logo-text">🎟️ Event Ticketing</span></RouterLink>

      <div class="nav-links">
        <RouterLink to="/events">{{ t('browse') }}</RouterLink>
        <RouterLink v-if="auth.isLoggedIn && !auth.isStaff" to="/tickets">{{ t('myTickets') }}</RouterLink>
        <RouterLink v-if="auth.isOrganizer || auth.isAdmin" to="/organizer">{{ t('organizer') }}</RouterLink>
        <RouterLink v-if="auth.isStaff || auth.isOrganizer || auth.isAdmin" to="/scanner">{{ t('scanner') }}</RouterLink>
        <RouterLink v-if="auth.isAdmin" to="/admin">{{ t('admin') }}</RouterLink>
      </div>

      <div class="nav-auth">
        <select class="lang" :value="locale" @change="setLocale($event.target.value)" :aria-label="t('language')">
          <option v-for="l in languages" :key="l" :value="l">{{ l.toUpperCase() }}</option>
        </select>
        <RouterLink to="/cart" class="btn btn-outline btn-sm" :aria-label="t('cart')">🛒 {{ cart.count }}</RouterLink>
        <template v-if="auth.isLoggedIn">
          <RouterLink to="/profile" class="user-name">{{ auth.user.name }}</RouterLink>
          <button class="btn btn-outline btn-sm" @click="handleLogout">{{ t('logout') }}</button>
        </template>
        <template v-else>
          <RouterLink to="/login" class="btn btn-outline btn-sm">{{ t('login') }}</RouterLink>
          <RouterLink to="/register" class="btn btn-primary btn-sm">{{ t('signup') }}</RouterLink>
        </template>
      </div>
    </div>
  </nav>
</template>

<script setup>
import { useAuthStore } from '../store/auth.js'
import { useCartStore } from '../store/cart.js'
import { useRouter } from 'vue-router'
import { useI18n } from '../i18n.js'

const auth = useAuthStore()
const cart = useCartStore()
const router = useRouter()
const { t, locale, setLocale, languages } = useI18n()

function handleLogout() {
  auth.logout()
  router.push('/')
}
</script>

<style scoped>
.navbar { position: fixed; top: 0; left: 0; right: 0; z-index: 100; background: rgba(10,10,15,0.9); backdrop-filter: blur(16px); border-bottom: 1px solid var(--border); height: 64px; }
.nav-inner { display: flex; align-items: center; height: 100%; gap: 28px; }
.logo { font-family: 'Syne', sans-serif; font-weight: 800; font-size: 1.1rem; color: var(--text); white-space: nowrap; }
.nav-links { display: flex; gap: 22px; flex: 1; overflow-x: auto; }
.nav-links a { color: var(--text-muted); font-size: 0.9rem; font-weight: 500; transition: color 0.2s; white-space: nowrap; }
.nav-links a:hover, .nav-links a.router-link-active { color: var(--accent); }
.nav-auth { display: flex; align-items: center; gap: 10px; }
.user-name { font-size: 0.85rem; color: var(--text-muted); max-width: 140px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.lang { background: var(--surface-2); color: var(--text); border: 1px solid var(--border); border-radius: 6px; padding: 5px 6px; font-size: 0.8rem; }
@media (max-width: 800px) { .nav-inner { gap: 10px; } .user-name { display: none; } }
</style>
