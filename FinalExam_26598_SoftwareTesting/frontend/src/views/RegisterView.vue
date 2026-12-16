<template>
  <div class="auth-page">
    <div class="auth-card card">
      <div class="auth-header"><h1>Create your account</h1><p>Buy tickets or sell them as an organizer</p></div>

      <div v-if="done" class="stack">
        <div class="success-msg" role="status">{{ done.message }}</div>
        <p v-if="done.devVerificationToken" class="muted small">Dev mode: your verification token is <code>{{ done.devVerificationToken }}</code>.
          <RouterLink :to="`/verify?token=${done.devVerificationToken}`" style="color: var(--accent)">Verify now</RouterLink></p>
        <p v-if="done.devOtp && !done.devVerificationToken" class="muted small">Dev mode: your SMS code is <code>{{ done.devOtp }}</code>.
          <RouterLink :to="`/verify?phone=${encodeURIComponent(form.phone)}&code=${done.devOtp}`" style="color: var(--accent)">Verify now</RouterLink></p>
        <RouterLink to="/login" class="btn btn-outline full-width">Go to login</RouterLink>
      </div>

      <form v-else class="auth-form" @submit.prevent="submit" novalidate>
        <div class="form-group">
          <label for="name">Full name</label>
          <input id="name" v-model="form.name" autocomplete="name" :aria-invalid="!!errors.name" />
          <span v-if="errors.name" class="field-error">{{ errors.name }}</span>
        </div>
        <div class="form-group">
          <label for="email">Email</label>
          <input id="email" v-model="form.email" type="email" autocomplete="email" :aria-invalid="!!errors.email" />
          <span v-if="errors.email" class="field-error">{{ errors.email }}</span>
        </div>
        <div class="form-group">
          <label for="phone">Phone (optional if you gave an email)</label>
          <input id="phone" v-model="form.phone" inputmode="tel" placeholder="+250788000000" :aria-invalid="!!errors.phone" />
          <span v-if="errors.phone" class="field-error">{{ errors.phone }}</span>
        </div>
        <div class="form-group">
          <label for="password">Password</label>
          <input id="password" v-model="form.password" type="password" autocomplete="new-password" :aria-invalid="!!errors.password" />
          <span v-if="errors.password" class="field-error">{{ errors.password }}</span>
        </div>
        <div class="form-group">
          <label for="role">I want to</label>
          <select id="role" v-model="form.role"><option value="ATTENDEE">Buy tickets (Attendee)</option><option value="ORGANIZER">Create and sell events (Organizer)</option></select>
        </div>
        <div class="form-group">
          <label class="row" style="text-transform: none; font-size: 0.85rem;">
            <input type="checkbox" v-model="form.consent" /> I accept the privacy policy and consent to my data being processed (GDPR)
          </label>
          <span v-if="errors.consent" class="field-error">{{ errors.consent }}</span>
        </div>
        <div v-if="error" class="error-msg" role="alert">{{ error }}</div>
        <button type="submit" class="btn btn-primary full-width" :disabled="loading">{{ loading ? 'Creating account...' : 'Create account' }}</button>
      </form>
      <div class="auth-footer">Already registered? <RouterLink to="/login" style="color: var(--accent)">Sign in</RouterLink></div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { authApi, errMsg, fieldErrors } from '../api/index.js'
import { useI18n } from '../i18n.js'

const { locale } = useI18n()
const loading = ref(false)
const error = ref('')
const errors = ref({})
const done = ref(null)
const form = ref({ name: '', email: '', phone: '', password: '', role: 'ATTENDEE', consent: false })

async function submit() {
  loading.value = true
  error.value = ''
  errors.value = {}
  try {
    done.value = (await authApi.register({ ...form.value, language: locale.value })).data
  } catch (e) {
    errors.value = fieldErrors(e)       // field-level errors; no account is created (REQ-1)
    if (!Object.keys(errors.value).length) error.value = errMsg(e)
  } finally { loading.value = false }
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
