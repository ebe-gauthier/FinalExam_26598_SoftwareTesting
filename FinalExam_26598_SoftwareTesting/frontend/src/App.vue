<template>
  <div id="app-root">
    <a href="#main" class="skip-link">Skip to content</a>
    <NavBar />
    <main id="main" tabindex="-1">
      <RouterView />
    </main>
    <footer class="site-footer">
      <span>Event Ticketing System v1.0</span> ·
      <RouterLink to="/help">{{ t('help') }}</RouterLink> ·
      <a href="http://localhost:8080/swagger-ui.html" target="_blank" rel="noopener">API docs</a>
    </footer>
  </div>
</template>

<script setup>
import NavBar from './components/NavBar.vue'
import { useI18n } from './i18n.js'

const { t } = useI18n()
</script>

<style scoped>
#app-root { min-height: 100vh; display: flex; flex-direction: column; }
main { flex: 1; padding-top: 70px; outline: none; }
</style>
