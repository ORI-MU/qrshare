<template>
  <div class="page-body">
    <section class="hero">
      <span class="hero-ghost" aria-hidden="true">SETTINGS</span>
      <h1><span class="br">[</span>系统设置<span class="br">]</span></h1>
    </section>
    <div class="reg-strip" aria-hidden="true"><i class="m"></i><i class="c"></i><i class="y"></i><i class="line"></i></div>
    <div class="settings-grid">
      <div class="settings-stack">
        <section class="panel">
          <div class="panel-head">
            <div><div class="panel-title">外观主题</div><div class="panel-sub" style="margin-top:5px;padding-left:11px">选择你喜欢的界面配色，设置会保存在本机浏览器里。</div></div>
          </div>
          <div class="theme-cards">
            <button class="theme-card" :class="{ active: theme.mode === 'dark' }" type="button" @click="theme.apply('dark')">
              <div class="theme-preview tp-dark" aria-hidden="true">
                <div class="tp-side"><div class="tp-bar"></div><div class="tp-line"></div><div class="tp-line short"></div><div class="tp-line"></div></div>
                <div class="tp-main"><div class="tp-bar"></div><div class="tp-line short"></div><div class="tp-block">QR</div></div>
              </div>
              <div class="theme-label">夜间模式 <small>深色背景</small></div>
            </button>
            <button class="theme-card" :class="{ active: theme.mode === 'light' }" type="button" @click="theme.apply('light')">
              <div class="theme-preview tp-light" aria-hidden="true">
                <div class="tp-side"><div class="tp-bar"></div><div class="tp-line"></div><div class="tp-line short"></div><div class="tp-line"></div></div>
                <div class="tp-main"><div class="tp-bar"></div><div class="tp-line short"></div><div class="tp-block">QR</div></div>
              </div>
              <div class="theme-label">日间模式 <small>浅色纸感</small></div>
            </button>
          </div>
        </section>
        <section class="panel">
          <div class="panel-head"><div class="panel-title">个人资料</div></div>
          <form class="form-stack" novalidate @submit.prevent="saveProfile">
            <div v-if="profileError" class="form-error" role="alert">{{ profileError }}</div>
            <div class="form-field">
              <label for="profile-username">用户名 <small>登录账号，不可修改</small></label>
              <input id="profile-username" class="input" :value="auth.user?.username || ''" disabled />
            </div>
            <div class="form-field">
              <label for="profile-name">昵称 <small>在群组和二维码详情中显示</small></label>
              <input id="profile-name" v-model="profile.displayName" class="input" maxlength="30" placeholder="请输入昵称" />
            </div>
            <div class="form-field">
              <label for="profile-email">邮箱 <small>选填</small></label>
              <input id="profile-email" v-model.trim="profile.email" class="input" type="email" maxlength="100" placeholder="name@example.com" />
            </div>
            <div class="form-actions">
              <button class="btn btn-signal" type="submit" :disabled="saving"><SvgIcon v-if="saving" name="refresh" class="spin" />{{ saving ? '正在保存…' : '保存资料' }}</button>
            </div>
          </form>
        </section>
      </div>
      <div class="settings-stack">
        <section class="panel">
          <div class="panel-head"><div class="panel-title">账号</div></div>
          <div class="current-group-box" style="margin-bottom:12px">
            <div class="cgb-label">当前登录</div>
            <div class="cgb-name">{{ auth.displayName }}</div>
            <div class="cgb-desc" style="margin-bottom:0">用户名 @{{ auth.user?.username }}<span style="margin:0 6px;opacity:.5">/</span>{{ auth.user?.role === 'ADMIN' ? '管理员' : '普通用户' }}</div>
          </div>
          <button class="btn btn-ghost btn-block" type="button" @click="logout"><SvgIcon name="logout" />退出登录</button>
        </section>
        <section class="panel">
          <div class="panel-head"><div class="panel-title">关于群码分享</div></div>
          <div class="join-tips">
            <p><b>群码分享 v1.0.0</b> 是一个面向群组的二维码分享系统：为团队创建独立的分享空间，将邀请、链接、文本和图片统一收进二维码里。</p>
            <p style="margin-top:8px">所有二维码都可以在群组内共享查看，创建者和群主可以编辑或停用；群组邀请二维码由系统自动生成并保留。</p>
            <p style="margin-top:8px">界面配色跟随上方选择，随后端、数据库一起可以在本地或云端运行。</p>
          </div>
        </section>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import SvgIcon from '../components/SvgIcon.vue'
import { useAuthStore } from '../stores/auth'
import { useGroupStore } from '../stores/group'
import { useThemeStore } from '../stores/theme'

const router = useRouter()
const auth = useAuthStore()
const groupStore = useGroupStore()
const theme = useThemeStore()
const profile = reactive({ displayName: auth.user?.displayName || '', email: auth.user?.email || '' })
const saving = ref(false)
const profileError = ref('')

watch(() => auth.user, (u) => { profile.displayName = u?.displayName || ''; profile.email = u?.email || '' })

async function saveProfile() {
  profileError.value = ''
  const displayName = profile.displayName.trim()
  if (!displayName) { profileError.value = '昵称不能为空'; return }
  if (displayName.length > 30) { profileError.value = '昵称最多 30 个字符'; return }
  const email = profile.email.trim()
  if (email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) { profileError.value = '邮箱格式不正确'; return }
  saving.value = true
  try {
    await auth.updateProfile({ displayName, email: email || null })
    ElMessage.success('个人资料已更新')
  } catch (e) { profileError.value = e.message || '保存失败，请稍后再试' }
  finally { saving.value = false }
}

async function logout() {
  await auth.logout()
  groupStore.reset()
  ElMessage.success('已退出登录')
  router.replace({ name: 'login' })
}
</script>
