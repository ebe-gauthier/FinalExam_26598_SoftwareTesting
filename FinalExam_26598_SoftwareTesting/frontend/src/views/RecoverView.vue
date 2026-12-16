<template>
  <div class="auth-page">
    <div class="auth-card card">
      <div class="auth-header"><h1>Reset password</h1></div>
      <div v-if="msg" class="success-msg" role="status">{{ msg }}</div>
      <div v-if="error" class="error-msg" role="alert">{{ error }}</div>

      <form v-if="!hasToken" class="auth-form" @submit.prevent="forgot">
        <div class="form-group"><label for="id">Email or phone</label><input id="id" v-model="identifier" required /></div>
        <button class="btn btn-primary full-width">Send reset link</button>
        <p v-if="devToken" class="muted small">Dev mode token: <code>{{ devToken }}</code>
          <a href="#" @click.prevent="token = devToken; hasToken = true" style="color: var(--accent)">use it</a></p>
        <a href="#" class="small" style="color: var(--accent)" @click.prevent="hasToken = true">I already have a token</a>
      </form>

      <form v-else class="auth-form" @submit.prevent="reset">
        <div class="form-group"><label for="tk">Reset token</label><input id="tk" v-model="token" required /></div>
        <div class="form-group"><label for="np">New password</label><input id="np" type="password" v-model="password" autocomplete="new-password" required />
          <span v-if="errors.password" class="field-error">{{ errors.password }}</span></div>
        <button class="btn btn-primary full-width">Set new password</button>
      </form>
      <div class="auth-footer"><RouterLink to="/login" style="color: var(--accent)">Back to login</RouterLink></div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { authApi, errMsg, fieldErrors } from '../api/index.js'

const identifier = ref('')
const token = ref('')
const password = ref('')
const hasToken = ref(false)
const devToken = ref('')
const msg = ref('')
const error = ref('')
const errors = ref({})

async function forgot() {
  msg.value = ''; error.value = ''
  try { const r = (await authApi.forgot({ identifier: identifier.value })).data; msg.value = r.message; devToken.value = r.devResetToken || '' } catch (e) { error.value = errMsg(e) }
}
async function reset() {
  msg.value = ''; error.value = ''; errors.value = {}
  try { msg.value = (await authApi.reset({ token: token.value, password: password.value })).data.message } catch (e) { errors.value = fieldErrors(e); error.value = errMsg(e) }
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
