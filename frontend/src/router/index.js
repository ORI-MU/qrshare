import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import AppShell from '../layouts/AppShell.vue'
import LoginView from '../views/LoginView.vue'
import RegisterView from '../views/RegisterView.vue'
import DashboardView from '../views/DashboardView.vue'
import GroupsView from '../views/GroupsView.vue'
import QrManageView from '../views/QrManageView.vue'
import JoinView from '../views/JoinView.vue'
import MembersView from '../views/MembersView.vue'
import SettingsView from '../views/SettingsView.vue'
import AdminView from '../views/AdminView.vue'
import PublicShareView from '../views/PublicShareView.vue'
import NotFoundView from '../views/NotFoundView.vue'

const routes = [
  { path: '/login', name: 'login', component: LoginView, meta: { public: true, guest: true, title: '登录' } },
  { path: '/register', name: 'register', component: RegisterView, meta: { public: true, guest: true, title: '注册' } },
  { path: '/s/:token', name: 'share', component: PublicShareView, meta: { public: true, title: '分享' } },
  {
    path: '/', component: AppShell,
    children: [
      { path: '', name: 'dashboard', component: DashboardView, meta: { title: '工作台', crumb: ['工作台', '总览'] } },
      { path: 'groups', name: 'groups', component: GroupsView, meta: { title: '群组管理', crumb: ['工作台', '群组', '群组管理'] } },
      { path: 'qrcodes', name: 'qrcodes', component: QrManageView, meta: { title: '二维码管理', crumb: ['工作台', '群组', '二维码管理'] } },
      { path: 'join', name: 'join', component: JoinView, meta: { title: '加入群组', crumb: ['工作台', '群组', '加入群组'] } },
      { path: 'members', name: 'members', component: MembersView, meta: { title: '成员管理', crumb: ['工作台', '群组', '成员管理'] } },
      { path: 'settings', name: 'settings', component: SettingsView, meta: { title: '系统设置', crumb: ['工作台', '系统设置'] } }
      ,{ path: 'admin', name: 'admin', component: AdminView, meta: { title: '管理后台', crumb: ['工作台', '管理后台'], requiresAdmin: true } }
    ]
  },
  { path: '/:pathMatch(.*)*', name: 'notfound', component: NotFoundView, meta: { public: true, title: '页面不存在' } }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) return savedPosition
    return { top: 0 }
  }
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  if (!to.meta.public) {
    if (!auth.token) {
      return { name: 'login', query: to.fullPath && to.fullPath !== '/' ? { redirect: to.fullPath } : {} }
    }
    if (!auth.booted || !auth.user) {
      await auth.fetchMe()
      if (!auth.token) return { name: 'login', query: { redirect: to.fullPath } }
    }
  }
  if (to.meta.guest && auth.token) return { name: 'dashboard' }
  if (to.meta.requiresAdmin && auth.user?.role !== 'ADMIN') return { name: 'dashboard' }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · 群码分享` : '群码分享'
})

export default router
