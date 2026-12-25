<template>
  <div class="shell">
    <aside class="rail" :class="{ open: mobileOpen }">
      <button class="rail-close" type="button" aria-label="关闭导航" @click="mobileOpen = false"><SvgIcon name="close" /></button>
      <div class="brand" role="link" tabindex="0" @click="go('/')" @keyup.enter="go('/')">
        <span class="brand-mark">群</span>
        <span class="brand-text"><span class="brand-name">群码分享</span><span class="brand-sub">GROUP QR SHARE</span></span>
      </div>
      <nav aria-label="主导航">
        <div class="nav-label">工作台</div>
        <button class="nav-item" :class="{ active: isActive('/') }" type="button" @click="go('/')"><SvgIcon name="grid" /><span>总览</span></button>
        <button class="nav-item" :class="{ active: isActive('/groups') }" type="button" @click="go('/groups')"><SvgIcon name="users" /><span>群组管理</span></button>
        <button class="nav-item" :class="{ active: isActive('/qrcodes') }" type="button" @click="go('/qrcodes')"><SvgIcon name="qr" /><span>二维码管理</span><span v-if="groupStore.currentGroup" class="nav-count">{{ groupStore.currentGroup.qrCount }}</span></button>
        <div class="nav-label">群组</div>
        <button class="nav-item" :class="{ active: isActive('/join') }" type="button" @click="go('/join')"><SvgIcon name="scan" /><span>扫码加入</span></button>
        <button class="nav-item" :class="{ active: isActive('/members') }" type="button" @click="go('/members')"><SvgIcon name="user" /><span>成员管理</span></button>
        <div class="nav-label">设置</div>
        <button class="nav-item" :class="{ active: isActive('/settings') }" type="button" @click="go('/settings')"><SvgIcon name="sliders" /><span>系统设置</span></button>
        <template v-if="auth.isAdmin">
          <div class="nav-label">管理</div>
          <button class="nav-item" :class="{ active: isActive('/admin') }" type="button" @click="go('/admin')"><SvgIcon name="key" /><span>管理后台</span><span class="nav-count">全局</span></button>
        </template>
      </nav>
      <div class="rail-bottom">
        <div class="rail-group" role="button" tabindex="0" @click="go('/groups')" @keyup.enter="go('/groups')">
          <div class="rg-label"><span>当前群组</span><b v-if="groupStore.currentGroup">GROUP-{{ pad(groupStore.currentGroup.id) }}</b></div>
          <template v-if="groupStore.currentGroup">
            <div class="rg-name">{{ groupStore.currentGroup.name }}</div>
            <div class="rg-meta"><i class="rg-dot"></i><span>{{ groupStore.currentGroup.memberCount }} 位成员</span><i></i><span>{{ groupStore.currentGroup.qrCount }} 个二维码</span></div>
          </template>
          <template v-else>
            <div class="rg-name">暂未加入群组</div>
            <div class="rg-meta"><span>点击创建或加入一个群组</span></div>
          </template>
        </div>
        <div class="rail-ver"><span>v1.0.0</span><span>2026.12</span></div>
      </div>
    </aside>
    <div v-if="mobileOpen" class="rail-backdrop" @click="mobileOpen = false"></div>
    <div class="main">
      <header class="topbar">
        <div class="top-left">
          <button class="hamburger" type="button" aria-label="打开导航" @click="mobileOpen = true"><SvgIcon name="menu" /></button>
          <div class="crumb" aria-label="当前位置">
            <template v-for="(c, i) in crumbs" :key="i">
              <span v-if="i > 0" class="sep">/</span>
              <b v-if="i === crumbs.length - 1">{{ c }}</b>
              <button v-else-if="crumbPath(c)" class="crumb-link" type="button" @click="go(crumbPath(c))">{{ c }}</button>
              <span v-else>{{ c }}</span>
            </template>
          </div>
        </div>
        <div class="top-right">
          <form class="search" role="search" @submit.prevent="submitSearch">
            <SvgIcon name="search" />
            <input ref="searchInput" v-model="keyword" type="search" placeholder="搜索二维码标题或描述" aria-label="搜索二维码" />
            <kbd>Ctrl K</kbd>
          </form>
          <button class="icon-btn" type="button" :title="themeStore.mode === 'dark' ? '切换到日间模式' : '切换到夜间模式'" :aria-label="themeStore.mode === 'dark' ? '切换到日间模式' : '切换到夜间模式'" @click="themeStore.toggle()">
            <SvgIcon :name="themeStore.mode === 'dark' ? 'sun' : 'moon'" />
          </button>
          <el-dropdown trigger="click" popper-class="user-menu" @command="onUserCommand">
            <button class="avatar-btn" type="button" aria-label="账号菜单">
              <span class="avatar">{{ initialOf(auth.displayName) }}</span>
              <span class="avatar-name">{{ auth.displayName }}</span>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="settings">个人设置</el-dropdown-item>
                <el-dropdown-item v-if="auth.isAdmin" command="admin">管理后台</el-dropdown-item>
                <el-dropdown-item command="qrcodes">二维码管理</el-dropdown-item>
                <el-dropdown-item command="theme">{{ themeStore.mode === 'dark' ? '切换到日间模式' : '切换到夜间模式' }}</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>
      <router-view />
      <footer class="app-footer">
        <span class="on"><i></i>服务运行正常</span>
        <span>群码分享<span class="sep">/</span>简单、清爽的群组二维码工具</span>
      </footer>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import SvgIcon from '../components/SvgIcon.vue'
import { useAuthStore } from '../stores/auth'
import { useGroupStore } from '../stores/group'
import { useThemeStore } from '../stores/theme'
import { initialOf, pad } from '../utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const groupStore = useGroupStore()
const themeStore = useThemeStore()

const mobileOpen = ref(false)
const keyword = ref(route.name === 'qrcodes' ? String(route.query.keyword || '') : '')
const searchInput = ref(null)
const crumbs = computed(() => route.meta.crumb || ['工作台'])
const crumbTargets = { '工作台': '/', '群组': '/groups' }
function crumbPath(label) { return crumbTargets[label] || '' }

function go(path) { mobileOpen.value = false; if (route.path !== path) router.push(path) }
function isActive(path) { return path === '/' ? route.path === '/' : route.path === path || (path === '/groups' && false) }

function submitSearch() {
  const q = keyword.value.trim()
  mobileOpen.value = false
  router.push({ name: 'qrcodes', query: q ? { keyword: q } : {} })
}

async function onUserCommand(cmd) {
  if (cmd === 'settings') go('/settings')
  else if (cmd === 'admin') go('/admin')
  else if (cmd === 'qrcodes') go('/qrcodes')
  else if (cmd === 'theme') themeStore.toggle()
  else if (cmd === 'logout') {
    await auth.logout()
    groupStore.reset()
    ElMessage.success('已退出登录')
    router.replace({ name: 'login' })
  }
}

function onKeydown(e) {
  if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
    e.preventDefault()
    nextTick(() => searchInput.value?.focus())
  }
}

watch(() => route.name, (name) => { if (name === 'qrcodes') keyword.value = String(route.query.keyword || ''); else keyword.value = '' })
watch(() => route.fullPath, () => { mobileOpen.value = false })

onMounted(async () => {
  window.addEventListener('keydown', onKeydown)
  try { await groupStore.fetchGroups() } catch (e) { if (e.status !== 401) ElMessage.error(e.message || '群组信息加载失败') }
})
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>
