<template>
  <div class="auth-page">
    <section class="auth-side">
      <div class="brand">
        <span class="brand-mark">群</span>
        <span class="brand-text"><span class="brand-name">群码分享</span><span class="brand-sub">GROUP QR SHARE</span></span>
      </div>
      <div class="auth-side-copy">
        <div class="auth-kicker">群组二维码分享系统</div>
        <h1 class="auth-title">建一个群，<br /><em>让分享变简单。</em></h1>
        <p class="auth-desc">注册后即可创建自己的群组，邀请成员加入，并把链接、文本、图片和群组邀请统一做成二维码分享出去。</p>
      </div>
      <div class="auth-ghost">JOIN</div>
      <div class="auth-foot"><span>GROUP QR SHARE</span><span>简单 / 清爽 / 好管理</span></div>
    </section>
    <section class="auth-form-side">
      <div class="auth-top-actions">
        <button class="icon-btn" type="button" :title="theme.mode === 'dark' ? '切换到日间模式' : '切换到夜间模式'" :aria-label="theme.mode === 'dark' ? '切换到日间模式' : '切换到夜间模式'" @click="theme.toggle()"><SvgIcon :name="theme.mode === 'dark' ? 'sun' : 'moon'" /></button>
      </div>
      <div class="auth-form-card">
        <h2>创建账号</h2>
        <p class="sub">填写下面的信息，马上开始使用群码分享。</p>
        <form class="auth-form" novalidate @submit.prevent="submit">
          <div v-if="error" class="auth-error" role="alert">{{ error }}</div>
          <div class="form-field">
            <label for="reg-name">昵称</label>
            <input id="reg-name" v-model.trim="form.displayName" class="input" autocomplete="nickname" placeholder="在群组中显示的名字" maxlength="30" />
          </div>
          <div class="form-field">
            <label for="reg-username">用户名 <small>3–20 位字母、数字或下划线</small></label>
            <input id="reg-username" v-model.trim="form.username" class="input" autocomplete="username" placeholder="用于登录，例如 zhangsan" maxlength="20" />
          </div>
          <div class="form-field">
            <label for="reg-email">邮箱 <small>选填</small></label>
            <input id="reg-email" v-model.trim="form.email" class="input" type="email" autocomplete="email" placeholder="name@example.com" maxlength="100" />
          </div>
          <div class="form-row">
            <div class="form-field">
              <label for="reg-password">密码 <small>至少 6 位</small></label>
              <input id="reg-password" v-model="form.password" class="input" type="password" autocomplete="new-password" placeholder="设置密码" maxlength="64" />
            </div>
            <div class="form-field">
              <label for="reg-confirm">确认密码</label>
              <input id="reg-confirm" v-model="form.confirm" class="input" type="password" autocomplete="new-password" placeholder="再输入一次" maxlength="64" />
            </div>
          </div>
          <button class="btn btn-signal btn-lg" type="submit" :disabled="loading">
            <SvgIcon v-if="loading" name="refresh" class="spin" />{{ loading ? '正在注册…' : '注册并登录' }}
          </button>
        </form>
        <p class="auth-switch">已经有账号？<router-link to="/login">返回登录</router-link></p>
      </div>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import SvgIcon from '../components/SvgIcon.vue'
import { useAuthStore } from '../stores/auth'
import { useThemeStore } from '../stores/theme'

const router = useRouter()
const auth = useAuthStore()
const theme = useThemeStore()
const form = reactive({ displayName: '', username: '', email: '', password: '', confirm: '' })
const loading = ref(false)
const error = ref('')

function validate() {
  if (!form.displayName) return '请填写昵称'
  if (form.displayName.length > 30) return '昵称最多 30 个字符'
  if (!/^[a-zA-Z0-9_]{3,20}$/.test(form.username)) return '用户名需为 3–20 位字母、数字或下划线'
  if (form.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) return '邮箱格式不正确'
  if (form.password.length < 6 || form.password.length > 64) return '密码长度需为 6–64 位'
  if (form.password !== form.confirm) return '两次输入的密码不一致'
  return ''
}

async function submit() {
  error.value = validate()
  if (error.value) return
  loading.value = true
  try {
    const payload = { username: form.username, password: form.password, displayName: form.displayName }
    if (form.email) payload.email = form.email
    await auth.register(payload)
    ElMessage.success('注册成功，已自动登录')
    router.replace('/')
  } catch (e) { error.value = e.message || '注册失败，请稍后再试' }
  finally { loading.value = false }
}
</script>
