import { createRouter, createWebHistory } from 'vue-router'
import { trackPage } from '../analytics'

const pages = ['/', '/explore', '/planner', '/travel-test', '/desktop', '/collection', '/trips', '/island', '/records', '/community', '/hot-places', '/tourism-updates', '/account', '/notifications', '/login', '/signup', '/forgot-password', '/reset-password', '/terms']
const emptyView = { render: () => null }
const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    ...pages.map(path => ({ path, component: emptyView })),
    { path: '/admin', name: 'admin', component: emptyView },
    { path: '/:pathMatch(.*)*', name: 'not-found', component: emptyView },
  ],
  scrollBehavior: to => to.hash === '#visit-check' ? { el: to.hash, top: 16 } : { top: 0 },
})

router.afterEach((to, from, failure) => {
  if (!failure && (to.path !== from.path || !from.matched.length)) trackPage(to.path)
})

export default router
