<template>
  <div class="auth-page">
    <div class="auth-card card">
      <div class="auth-header"><h1>Verify your account</h1></div>
      <div v-if="msg" class="success-msg" role="status">{{ msg }} <RouterLink to="/login" style="text-decoration: underline;">Log in</RouterLink></div>
      <div v-if="error" class="error-msg" role="alert">{{ error }}</div>
      <form class="auth-form" @submit.prevent="verifyEmail">
        <div class="form-group"><label for="tok">Email verification token</label><input id="tok" v-model="token" /></div>
        <button class="btn btn-primary full-width">Verify email</button>
      </form>
      <div class="divider">or verify your phone</div>
      <form class="auth-form" @submit.prevent="verifyPhone">
        <div class="form-group"><label for="ph">Phone</label><input id="ph" v-model="phone" /></div>
        <div class="form-group"><label for="code">SMS code</label><input id="code" v-model="code" inputmode="numeric" /></div>
        <button class="btn btn-outline full-width">Verify phone</button>
      </form>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { authApi, errMsg } from '../api/index.js'

const route = useRoute()
const token = ref(route.query.token || '')
const phone = ref(route.query.phone || '')
const code = ref(route.query.code || '')
const msg = ref('')
const error = ref('')

async function verifyEmail() {
  msg.value = ''; error.value = ''
  try { msg.value = (await authApi.verifyEmail(token.value)).data.message } catch (e) { error.value = errMsg(e) }
}
async function verifyPhone() {
  msg.value = ''; error.value = ''
  try { msg.value = (await authApi.verifyOtp({ phone: phone.value, code: code.value })).data.message } catch (e) { error.value = errMsg(e) }
}
onMounted(() => { if (token.value) verifyEmail() })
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
.divider { text-align: center; color: var(--text-muted); margin: 16px 0; font-size: 0.8rem; }
</style>
