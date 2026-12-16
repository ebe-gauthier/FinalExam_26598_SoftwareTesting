<template>
  <div class="auth-page">
    <div class="auth-card card">
      <div class="auth-header">
        <h1>Welcome back</h1>
        <p>Sign in with your email or phone number</p>
      </div>
      <div v-if="$route.query.expired" class="error-msg" role="alert">Your session expired. Please log in again.</div>
      <form class="auth-form" @submit.prevent="handleLogin" novalidate>
        <div class="form-group">
          <label for="id">Email or phone</label>
          <input id="id" v-model="form.identifier" autocomplete="username" placeholder="you@example.com" required />
        </div>
        <div class="form-group">
          <label for="pw">Password</label>
          <input id="pw" v-model="form.password" type="password" autocomplete="current-password" placeholder="••••••••" required />
        </div>
        <div v-if="needCaptcha" class="form-group">
          <label class="row" style="text-transform:none;"><input type="checkbox" v-model="captcha" /> I am not a robot (CAPTCHA placeholder)</label>
        </div>
        <div v-if="error" class="error-msg" role="alert">{{ error }}</div>
        <button type="submit" class="btn btn-primary full-width" :disabled="loading">{{ loading ? 'Signing in...' : 'Sign In' }}</button>
      </form>

      <div class="divider">or</div>
      <button class="btn btn-outline full-width" type="button" @click="social('google')">Continue with Google (sandbox)</button>

      <div class="auth-footer">
        <RouterLink to="/recover" style="color: var(--accent)">Forgot password?</RouterLink><br />
        No account? <RouterLink to="/register" style="color: var(--accent)">Sign up</RouterLink>
      </div>
      <p class="muted small" style="margin-top: 14px;">Demo: attendee@tickets.local / Attendee@123 · organizer@tickets.local / Organizer@123 · staff@tickets.local / Staff@1234 · admin@tickets.local / Admin@123</p>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useAuthStore } from '../store/auth.js'
import { errMsg } from '../api/index.js'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const loading = ref(false)
const error = ref('')
const needCaptcha = ref(false)
const captcha = ref(false)
const form = ref({ identifier: '', password: '' })

function after() { router.push(route.query.redirect || auth.homePath()) }

async function handleLogin() {
  loading.value = true
  error.value = ''
  try {
    await auth.login(form.value.identifier, form.value.password, captcha.value ? 'human' : null)
    after()
  } catch (e) {
    error.value = errMsg(e, 'Login failed. Check your credentials.')
    if (e.response?.status === 429) needCaptcha.value = true
    if (e.response?.status === 401) needCaptcha.value = needCaptcha.value || false
  } finally { loading.value = false }
}

async function social(provider) {
  const email = prompt('Sandbox social login - enter the email of the account to sign in with:')
  if (!email) return
  try { await auth.social(provider, email, email.split('@')[0]); after() } catch (e) { error.value = errMsg(e) }
}
</script>

<style scoped>
.auth-page {
  min-height: calc(100vh - 64px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 24px;
}

.auth-card {
  width: 100%;
  max-width: 440px;
  padding: 40px;
}

.auth-header {
  text-align: center;
  margin-bottom: 32px;
}

.auth-icon {
  font-size: 2.5rem;
  margin-bottom: 12px;
}

.auth-header h1 {
  font-size: 1.8rem;
  margin-bottom: 6px;
}

.auth-header p {
  color: var(--text-muted);
  font-size: 0.9rem;
}

.auth-form {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.full-width {
  width: 100%;
  justify-content: center;
  padding: 12px;
  font-size: 1rem;
}

.auth-footer {
  margin-top: 24px;
  text-align: center;
  font-size: 0.9rem;
  color: var(--text-muted);
}
</style>
<style scoped>
.divider { text-align: center; color: var(--text-muted); margin: 14px 0; font-size: 0.8rem; }
</style>
