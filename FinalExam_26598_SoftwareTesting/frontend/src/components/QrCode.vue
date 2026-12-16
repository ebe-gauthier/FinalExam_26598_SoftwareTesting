<template>
  <img v-if="src" :src="src" class="qr-img" :alt="`QR code for ticket ${label}`" />
  <div v-else class="qr-img muted small">…</div>
</template>

<script setup>
import { ref, watch } from 'vue'
import QRCode from 'qrcode'

const props = defineProps({ value: String, label: String })
const src = ref('')

watch(() => props.value, async (v) => {
  src.value = v ? await QRCode.toDataURL(v, { margin: 1, width: 360, errorCorrectionLevel: 'M' }) : ''
}, { immediate: true })
</script>
