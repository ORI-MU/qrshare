<template>
  <IconSprite />
  <router-view />
</template>

<script setup>
import { onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import IconSprite from './components/IconSprite.vue'
import { useAuthStore } from './stores/auth'
import { useGroupStore } from './stores/group'

const router = useRouter()
const auth = useAuthStore()
const groups = useGroupStore()

function onAuthExpired() {
  auth.clearAuth()
  groups.reset()
  const cur = router.currentRoute.value
  if (cur.name !== 'login' && !cur.meta.public) {
    ElMessage.warning('登录状态已失效，请重新登录')
    router.replace({ name: 'login', query: { redirect: cur.fullPath } })
  }
}

onMounted(() => window.addEventListener('auth-expired', onAuthExpired))
onBeforeUnmount(() => window.removeEventListener('auth-expired', onAuthExpired))
</script>
