<template>
  <div class="auth-page">
    <section class="auth-side">
      <div class="brand">
        <span class="brand-mark">群</span>
        <span class="brand-text"><span class="brand-name">群码分享</span><span class="brand-sub">GROUP QR SHARE</span></span>
      </div>
      <div class="auth-side-copy">
        <div class="auth-kicker">群组二维码分享系统</div>
        <h1 class="auth-title">把群组的分享入口，<br /><em>收进一个二维码</em>里。</h1>
        <p class="auth-desc">群码分享帮助小组、社团和团队统一管理邀请与资源。创建群组、生成二维码、分享链接或图片，扫一扫就能加入或查看。</p>
      </div>
      <div class="auth-ghost">SHARE</div>
      <div class="auth-foot"><span>GROUP QR SHARE</span><span>简单 / 清爽 / 好管理</span></div>
    </section>
    <section class="auth-form-side">
      <div class="auth-top-actions">
        <button class="icon-btn" type="button" :title="theme.mode === 'dark' ? '切换到日间模式' : '切换到夜间模式'" :aria-label="theme.mode === 'dark' ? '切换到日间模式' : '切换到夜间模式'" @click="theme.toggle()"><SvgIcon :name="theme.mode === 'dark' ? 'sun' : 'moon'" /></button>
      </div>
      <div class="auth-form-card">
        <h2>欢迎回来</h2>
        <p class="sub">登录后继续管理你的群组与二维码。</p>
        <form class="auth-form" novalidate @submit.prevent="submit">
          <div v-if="error" class="auth-error" role="alert">{{ error }}</div>
          <div class="form-field">
            <label for="login-username">用户名</label>
            <input id="login-username" v-model.trim="form.username" class="input" autocomplete="username" placeholder="请输入用户名" maxlength="20" />
          </div>
          <div class="form-field">
            <label for="login-password">密码</label>
            <input id="login-password" v-model="form.password" class="input" type="password" autocomplete="current-password" placeholder="请输入密码" maxlength="64" />
          </div>
          <button class="btn btn-signal btn-lg" type="submit" :disabled="loading">
            <SvgIcon v-if="loading" name="refresh" class="spin" />{{ loading ? '正在登录…' : '登录' }}
          </button>
        </form>
        <p class="auth-switch">还没有账号？<router-link to="/register">立即注册</router-link></p>
      </div>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import SvgIcon from '../components/SvgIcon.vue'
import { useAuthStore } from '../stores/auth'
import { useThemeStore } from '../stores/theme'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const theme = useThemeStore()
const form = reactive({ username: '', password: '' })
const loading = ref(false)
const error = ref('')

async function submit() {
  error.value = ''
  if (!form.username || !form.password) { error.value = '请输入用户名和密码'; return }
  loading.value = true
  try {
    await auth.login({ username: form.username, password: form.password })
    ElMessage.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    let target = redirect && redirect.startsWith('/') && !redirect.startsWith('//') ? redirect : ''
    if (!target) target = auth.user?.role === 'ADMIN' ? '/admin' : '/'
    router.replace(target)
  } catch (e) { error.value = e.message || '登录失败，请稍后再试' }
  finally { loading.value = false }
}
</script>
