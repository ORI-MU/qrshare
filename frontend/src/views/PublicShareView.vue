<template>
  <div class="public-page">
    <header class="public-top">
      <div class="brand" role="link" tabindex="0" style="margin-bottom:0;padding:0" @click="goHome" @keyup.enter="goHome">
        <span class="brand-mark">群</span>
        <span class="brand-text"><span class="brand-name">群码分享</span><span class="brand-sub">GROUP QR SHARE</span></span>
      </div>
      <div style="display:flex;align-items:center;gap:8px">
        <button class="icon-btn" type="button" :title="theme.mode === 'dark' ? '切换到日间模式' : '切换到夜间模式'" :aria-label="theme.mode === 'dark' ? '切换到日间模式' : '切换到夜间模式'" @click="theme.toggle()"><SvgIcon :name="theme.mode === 'dark' ? 'sun' : 'moon'" /></button>
        <button class="btn btn-ghost" type="button" style="height:34px;padding:0 12px;font-size:12px" @click="goHome">进入工作台<SvgIcon name="arrow-right" /></button>
      </div>
    </header>

    <main class="public-main">
      <div v-if="loading" class="share-status">
        <SvgIcon name="refresh" class="spin" style="width:28px;height:28px;color:var(--ink-3)" />
        <h2 style="font-size:16px;font-weight:700">正在读取分享内容…</h2>
        <p>请稍候，马上就好。</p>
      </div>
      <div v-else-if="error" class="share-status">
        <div class="mark" style="clip-path:polygon(0 0,78% 0,100% 22%,100% 100%,0 100%)"><SvgIcon name="alert" style="width:26px;height:26px" /></div>
        <h2>{{ errorTitle }}</h2>
        <p>{{ error }}</p>
        <button class="btn btn-signal" type="button" @click="goHome"><SvgIcon name="arrow-right" />返回群码分享</button>
      </div>
      <article v-else-if="data" class="share-card">
        <div class="share-card-head">
          <span>{{ typeMeta(data.type).label }}分享</span>
          <span class="en">SHARE // {{ data.shareToken }}</span>
        </div>
        <div class="share-card-body">
          <span class="share-type" :class="'type-' + typeMeta(data.type).cls"><SvgIcon :name="typeIcon(data.type)" />{{ typeMeta(data.type).label }}</span>
          <h1 class="share-title">{{ data.title }}</h1>
          <p v-if="data.description" class="share-desc">{{ data.description }}</p>
          <div class="share-group-line">
            <span>来自群组</span><b>{{ data.groupName }}</b><i class="dot"></i><span>{{ data.memberCount }} 位成员</span><i class="dot"></i><span>分享者 {{ data.creatorName || '—' }}</span>
          </div>

          <template v-if="data.type === 'INVITE'">
            <div class="share-qr-wrap">
              <div class="share-qr">
                <img :src="publicApi.qrImageUrl(data.shareToken, 720)" :alt="data.groupName + ' 的群组邀请二维码'" draggable="false" />
                <i class="corner tl"></i><i class="corner tr"></i><i class="corner bl"></i><i class="corner br"></i>
              </div>
            </div>
            <div class="share-link-box">
              <div class="hint">// GROUP INVITE CODE / 群组邀请码</div>
              <div class="code">{{ data.inviteCode }}</div>
            </div>
            <p v-if="data.groupDescription" class="share-desc" style="margin-top:-4px">{{ data.groupDescription }}</p>
            <div class="share-actions">
              <button class="btn btn-signal" type="button" @click="joinGroup"><SvgIcon name="arrow-right" />{{ data.alreadyMember ? '已加入 · 进入工作台' : '加入群组' }}</button>
              <button class="btn btn-ghost" type="button" @click="copyValue(data.inviteCode, '邀请码已复制')"><SvgIcon name="copy" />复制邀请码</button>
            </div>
            <div class="share-url">邀请链接：{{ data.shareUrl || `${origin}/s/${data.shareToken}` }}</div>
          </template>

          <template v-else-if="data.type === 'LINK'">
            <div class="share-link-box" style="text-align:left">
              <div class="hint">// TARGET LINK / 目标链接</div>
              <a class="share-url" :href="data.content" target="_blank" rel="noopener noreferrer" style="color:var(--ink);text-decoration:underline;text-underline-offset:3px">{{ data.content }}</a>
            </div>
            <div class="share-actions">
              <a class="btn btn-signal" :href="data.content" target="_blank" rel="noopener noreferrer"><SvgIcon name="link" />打开链接</a>
              <button class="btn btn-ghost" type="button" @click="copyValue(data.content, '链接已复制')"><SvgIcon name="copy" />复制链接</button>
            </div>
          </template>

          <template v-else-if="data.type === 'TEXT'">
            <div class="share-text-box">{{ data.content }}</div>
            <div class="share-actions">
              <button class="btn btn-signal" type="button" @click="copyValue(data.content, '文本已复制')"><SvgIcon name="copy" />复制文本</button>
            </div>
          </template>

          <template v-else-if="data.type === 'IMAGE'">
            <div class="share-image-box"><img :src="imageSrc" :alt="data.title" /></div>
            <div class="share-actions">
              <a class="btn btn-signal" :href="imageSrc" target="_blank" rel="noopener noreferrer"><SvgIcon name="download" />查看 / 下载原图</a>
              <button class="btn btn-ghost" type="button" @click="copyValue(window.location.href, '页面链接已复制')"><SvgIcon name="copy" />复制本页链接</button>
            </div>
          </template>

          <div class="share-meta">
            <span>累计扫码 <b>{{ data.scanCount }}</b> 次</span>
            <span>{{ data.expiresAt ? '有效期至 ' + formatDateTime(data.expiresAt) : '永久有效' }}</span>
          </div>
          <div v-if="data.type !== 'INVITE'" class="share-url">分享链接：{{ data.shareUrl || `${origin}/s/${data.shareToken}` }}</div>
        </div>
      </article>
    </main>

    <footer class="public-foot">
      <span>群码分享 · 简单、清爽的群组二维码工具</span>
      <span>SCANNED AT {{ scannedAt }}</span>
    </footer>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import SvgIcon from '../components/SvgIcon.vue'
import { publicApi, typeMeta } from '../api'
import { ASSET_BASE } from '../api/http'
import { useAuthStore } from '../stores/auth'
import { useThemeStore } from '../stores/theme'
import { copyText, formatDateTime } from '../utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const theme = useThemeStore()
const loading = ref(true)
const error = ref('')
const errorTitle = ref('无法打开分享')
const data = ref(null)
const scannedAt = ref(formatDateTime(new Date()))
const origin = window.location.origin

const imageSrc = computed(() => {
  if (!data.value) return ''
  const u = data.value.imageUrl || data.value.content || ''
  if (!u) return ''
  return /^https?:/i.test(u) ? u : (ASSET_BASE || origin) + u
})

function typeIcon(type) {
  if (type === 'INVITE') return 'users'
  if (type === 'TEXT') return 'text'
  if (type === 'IMAGE') return 'image'
  return 'link'
}

async function load() {
  const token = String(route.params.token || '')
  loading.value = true; error.value = ''; data.value = null
  if (!token) { loading.value = false; error.value = '分享链接不完整，请重新扫描二维码。'; return }
  try {
    const res = await publicApi.share(token)
    data.value = res
    scannedAt.value = formatDateTime(new Date())
    publicApi.scan(token).then((r) => { if (data.value && r && typeof r.scanCount === 'number') data.value.scanCount = r.scanCount }).catch(() => {})
  } catch (e) {
    if (e.status === 410) { errorTitle.value = '二维码已失效'; error.value = e.message || '该二维码已停用或已过期。' }
    else if (e.status === 404) { errorTitle.value = '二维码不存在'; error.value = e.message || '分享链接有误，或者这个二维码已经被删除。' }
    else { errorTitle.value = '暂时无法打开'; error.value = e.message || '网络出了点问题，请稍后重试。' }
  } finally { loading.value = false }
}

async function copyValue(text, okMsg) {
  const ok = await copyText(text || '')
  ok ? ElMessage.success(okMsg || '已复制') : ElMessage.error('复制失败，请手动选择复制')
}

function goHome() {
  if (auth.token) router.push({ name: 'dashboard' })
  else router.push({ name: 'login' })
}

function joinGroup() {
  if (!data.value) return
  if (data.value.alreadyMember) { router.push({ name: 'dashboard' }); return }
  router.push({ name: 'join', query: { code: data.value.inviteCode || '' } })
}

watch(() => route.params.token, () => { load() })
load()
</script>
