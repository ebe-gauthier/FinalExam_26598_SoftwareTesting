<template>
  <div class="container" style="padding-top: 40px; padding-bottom: 60px; max-width: 800px;">
    <h1 class="page-title">Help center</h1>
    <p class="page-subtitle">Quick answers for attendees, organizers and gate staff.</p>
    <div class="stack">
      <details v-for="f in faqs" :key="f.q" class="card" style="padding: 16px 20px;">
        <summary style="cursor: pointer; font-weight: 600;">{{ f.q }}</summary>
        <p class="muted" style="margin-top: 10px;">{{ f.a }}</p>
      </details>
    </div>
  </div>
</template>

<script setup>
const faqs = [
  { q: 'How do I buy a ticket?', a: 'Open an event, choose a ticket type and quantity, add it to the cart, apply a promo code if you have one, then check out in three steps: review, payment, confirmation. Your tickets arrive by email/SMS and appear under My Tickets.' },
  { q: 'Why do I only have 10 minutes to pay?', a: 'When you continue to payment we hold your tickets so nobody else can buy them. If the time runs out the hold is released automatically.' },
  { q: 'Can I get a refund?', a: 'Yes, until the refund deadline set by the organizer (shown on the event). The platform fee is not refunded, unless the organizer cancels the event, in which case you get everything back.' },
  { q: 'Someone has a screenshot of my QR code.', a: 'Open My Tickets and press "Rotate QR". The old code stops working immediately and a new one is shown.' },
  { q: 'I am an organizer. Why can I not publish?', a: 'Only verified organizers can publish events. An administrator verifies new organizer accounts.' },
  { q: 'How does the scanner work offline?', a: 'Download the manifest for your event while online, scan with the network off, then press Sync when the connection returns. Tickets admitted at another gate meanwhile are reported as conflicts.' },
  { q: 'How do I delete my data?', a: 'Go to Profile and choose "Delete my account". Personal data is erased; anonymised transaction records are kept for tax purposes.' }
]
</script>
