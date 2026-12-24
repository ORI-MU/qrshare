<template>
  <div class="page-body">
    <section class="hero">
      <span class="hero-ghost" aria-hidden="true">JOIN</span>
      <h1><span class="br">[</span>加入群组<span class="br">]</span></h1>
    </section>
    <div class="reg-strip" aria-hidden="true"><i class="m"></i><i class="c"></i><i class="y"></i><i class="line"></i></div>
    <div class="join-wrap">
      <section class="panel">
        <div class="panel-head"><div class="panel-title">输入邀请信息</div></div>
        <div v-if="result" class="join-result">
          <SvgIcon name="check" />
          <h3>已加入「{{ result.name }}」</h3>
          <p>现在可以在群组里查看和分享二维码了。</p>
          <div style="display:flex;gap:8px;justify-content:center;flex-wrap:wrap">
            <button class="btn btn-signal" type="button" @click="router.push('/qrcodes')">进入二维码管理</button>
            <button class="btn btn-ghost" type="button" @click="resetForm">继续加入</button>
          </div>
        </div>
        <form v-else class="join-form" novalidate @submit.prevent="submit">
          <div v-if="error" class="form-error" role="alert">{{ error }}</div>
          <label for="invite-input">邀请码或邀请链接</label>
          <input id="invite-input" v-model.trim="code" class="input" placeholder="例如 AB12CD34，或粘贴邀请链接" autocomplete="off" spellcheck="false" />
          <div class="form-hint">邀请码为 8 位字母和数字，不区分大小写；也可以粘贴以 <b>/s/</b> 开头的完整邀请链接，或带有 <b>?code=</b> 的加入链接。</div>
          <button class="btn btn-signal btn-lg btn-block" type="submit" :disabled="loading"><SvgIcon v-if="loading" name="refresh" class="spin" />{{ loading ? '正在加入…' : '加入群组' }}</button>
        </form>
      </section>
      <div class="settings-stack">
        <section class="panel">
          <div class="panel-head"><div class="panel-title">怎么获取邀请码</div></div>
          <div class="join-tips">
            <p><b>向群主或群成员索取：</b>打开「群组管理」，复制群组卡片上的邀请码，或者直接分享群组邀请二维码。</p>
            <p style="margin-top:8px"><b>扫描邀请二维码：</b>打开系统里的「新成员邀请」二维码，扫码后会进入公开的邀请页面，登录后点击按钮即可加入。</p>
            <p style="margin-top:8px"><b>已经是成员：</b>再次输入同一个邀请码也不会重复加入，系统会直接切换到那个群组。</p>
          </div>
        </section>
        <section v-if="groupStore.currentGroup" class="panel">
          <div class="panel-head"><div class="panel-title">当前群组</div></div>
          <div class="current-group-box">
            <div class="cgb-label">正在使用</div>
            <div class="cgb-name">{{ groupStore.currentGroup.name }}</div>
            <div class="cgb-desc">{{ groupStore.currentGroup.description || '这个群组还没有填写简介。' }}</div>
            <div class="cgb-meta"><span><b>{{ groupStore.currentGroup.memberCount }}</b>位成员</span><span><b>{{ groupStore.currentGroup.qrCount }}</b>个二维码</span></div>
          </div>
        </section>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import SvgIcon from '../components/SvgIcon.vue'
import { useGroupStore } from '../stores/group'

const route = useRoute()
const router = useRouter()
const groupStore = useGroupStore()
const code = ref('')
const loading = ref(false)
const error = ref('')
const result = ref(null)

function normalizeInput(raw) {
  let v = String(raw || '').trim()
  if (!v) return ''
  const shareMatch = v.match(/\/s\/([A-Za-z0-9_-]+)/)
  if (shareMatch) return shareMatch[1]
  try {
    const url = new URL(v, window.location.origin)
    const c = url.searchParams.get('code')
    if (c) return c.trim()
  } catch (e) { /* not a URL */ }
  return v.replace(/\s+/g, '')
}

async function submit() {
  error.value = ''
  const value = normalizeInput(code.value)
  if (!value) { error.value = '请输入邀请码或邀请链接'; return }
  loading.value = true
  try {
    const g = await groupStore.joinGroup(value)
    result.value = g
    ElMessage.success(`已加入群组「${g.name}」`)
  } catch (e) { error.value = e.message || '加入失败，请检查邀请码是否正确' }
  finally { loading.value = false }
}

function resetForm() { result.value = null; code.value = ''; error.value = '' }

onMounted(() => {
  if (typeof route.query.code === 'string') code.value = route.query.code
})
</script>
