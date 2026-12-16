import { ref } from 'vue'

// Small built-in dictionary for the multi-language UI (SRS 1.4). Add a language by adding a block here.
const messages = {
  en: {
    browse: 'Browse Events', myTickets: 'My Tickets', cart: 'Cart', organizer: 'Organizer', scanner: 'Scanner', admin: 'Admin',
    login: 'Login', signup: 'Sign Up', logout: 'Logout', profile: 'Profile', help: 'Help',
    heroTitle: 'Find events. Get tickets. Walk in.', heroSub: 'Secure QR tickets, instant checkout and fast entry.',
    upcoming: 'Upcoming events', search: 'Search', filters: 'Filters', category: 'Category', location: 'Location',
    from: 'From', to: 'To', minPrice: 'Min price', maxPrice: 'Max price', all: 'All', noResults: 'No events match your search.',
    soldOut: 'Sold out', addToCart: 'Add to cart', joinWaitlist: 'Join waitlist', checkout: 'Checkout', promoCode: 'Promo code', apply: 'Apply',
    total: 'Total', subtotal: 'Subtotal', discount: 'Discount', platformFee: 'Platform fee', pay: 'Pay now', language: 'Language', currency: 'Currency'
  },
  fr: {
    browse: 'Événements', myTickets: 'Mes billets', cart: 'Panier', organizer: 'Organisateur', scanner: 'Scanner', admin: 'Admin',
    login: 'Connexion', signup: "S'inscrire", logout: 'Déconnexion', profile: 'Profil', help: 'Aide',
    heroTitle: 'Trouvez des événements. Achetez vos billets. Entrez.', heroSub: "Billets QR sécurisés, paiement instantané et entrée rapide.",
    upcoming: 'Événements à venir', search: 'Rechercher', filters: 'Filtres', category: 'Catégorie', location: 'Lieu',
    from: 'Du', to: 'Au', minPrice: 'Prix min', maxPrice: 'Prix max', all: 'Tous', noResults: 'Aucun événement ne correspond.',
    soldOut: 'Complet', addToCart: 'Ajouter au panier', joinWaitlist: "Liste d'attente", checkout: 'Paiement', promoCode: 'Code promo', apply: 'Appliquer',
    total: 'Total', subtotal: 'Sous-total', discount: 'Remise', platformFee: 'Frais de plateforme', pay: 'Payer', language: 'Langue', currency: 'Devise'
  }
}

function initial() {
  try { return localStorage.getItem('lang') || 'en' } catch { return 'en' }
}

const locale = ref(initial())

export function useI18n() {
  function t(key) { return messages[locale.value]?.[key] ?? messages.en[key] ?? key }
  function setLocale(l) {
    locale.value = l
    try { localStorage.setItem('lang', l) } catch { /* ignore */ }
    document.documentElement.lang = l
  }
  return { t, locale, setLocale, languages: Object.keys(messages) }
}

export function money(amount, currency = 'USD') {
  if (amount === null || amount === undefined) return ''
  try {
    return new Intl.NumberFormat(undefined, { style: 'currency', currency }).format(Number(amount))
  } catch {
    return `${Number(amount).toFixed(2)} ${currency}`
  }
}

export function formatDateTime(iso) {
  if (!iso) return ''
  return new Date(iso).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' })
}
