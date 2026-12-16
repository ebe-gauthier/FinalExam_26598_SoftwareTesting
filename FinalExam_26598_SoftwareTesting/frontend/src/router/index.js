import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../store/auth.js'

const routes = [
  { path: '/', name: 'Home', component: () => import('../views/HomeView.vue') },
  { path: '/events', name: 'Events', component: () => import('../views/EventsView.vue') },
  { path: '/events/:id', name: 'EventDetail', component: () => import('../views/EventDetailView.vue') },
  { path: '/cart', name: 'Cart', component: () => import('../views/CartView.vue') },
  { path: '/checkout', name: 'Checkout', component: () => import('../views/CheckoutView.vue'), meta: { requiresAuth: true } },
  { path: '/tickets', name: 'Tickets', component: () => import('../views/TicketsView.vue'), meta: { requiresAuth: true } },
  { path: '/profile', name: 'Profile', component: () => import('../views/ProfileView.vue'), meta: { requiresAuth: true } },
  { path: '/login', name: 'Login', component: () => import('../views/LoginView.vue') },
  { path: '/register', name: 'Register', component: () => import('../views/RegisterView.vue') },
  { path: '/verify', name: 'Verify', component: () => import('../views/VerifyView.vue') },
  { path: '/recover', name: 'Recover', component: () => import('../views/RecoverView.vue') },
  { path: '/help', name: 'Help', component: () => import('../views/HelpView.vue') },
  {
    path: '/organizer', name: 'Organizer', component: () => import('../views/OrganizerView.vue'),
    meta: { requiresAuth: true, roles: ['ORGANIZER', 'ADMIN'] }
  },
  {
    path: '/organizer/events/:id', name: 'OrganizerEvent', component: () => import('../views/OrganizerEventView.vue'),
    meta: { requiresAuth: true, roles: ['ORGANIZER', 'ADMIN'] }
  },
  {
    path: '/organizer/finance', name: 'OrganizerFinance', component: () => import('../views/OrganizerFinanceView.vue'),
    meta: { requiresAuth: true, roles: ['ORGANIZER', 'ADMIN'] }
  },
  {
    path: '/scanner', name: 'Scanner', component: () => import('../views/ScannerView.vue'),
    meta: { requiresAuth: true, roles: ['STAFF', 'ORGANIZER', 'ADMIN'] }
  },
  { path: '/admin', name: 'Admin', component: () => import('../views/AdminView.vue'), meta: { requiresAuth: true, roles: ['ADMIN'] } },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

// Route guard: authentication + role-based access (REQ-2)
router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.meta.requiresAuth && !auth.isLoggedIn) return { path: '/login', query: { redirect: to.fullPath } }
  if (to.meta.roles && !to.meta.roles.includes(auth.role)) return auth.homePath()
  return true
})

export default router
