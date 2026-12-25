<template>
  <div class="page-body">
    <section class="hero">
      <span class="hero-ghost" aria-hidden="true">OVERVIEW</span>
      <h1><span class="br">[</span>工作台<span class="br">]</span></h1>
    </section>
    <div class="reg-strip" aria-hidden="true"><i class="m"></i><i class="c"></i><i class="y"></i><i class="line"></i></div>
    <section class="metrics" aria-label="数据概览">
      <div class="metric"><div class="vbar"></div><div class="metric-body"><div class="m-label">活跃群组</div><div class="m-row"><span class="m-num">{{ two(stats.activeGroups) }}</span><span class="m-unit">个</span><span class="m-note mute">我加入的群组</span></div></div></div>
      <div class="metric"><div class="vbar"></div><div class="metric-body"><div class="m-label">二维码总数</div><div class="m-row"><span class="m-num">{{ two(stats.totalQrCodes) }}</span><span class="m-unit">个</span><span class="m-note mute">全部群组</span></div></div></div>
      <div class="metric"><div class="vbar"></div><div class="metric-body"><div class="m-label">今日扫码</div><div class="m-row"><span class="m-num">{{ two(stats.scansToday) }}</span><span class="m-unit">次</span><span class="m-note mute">累计 {{ stats.totalScans }} 次</span></div></div></div>
      <div class="metric"><div class="vbar"></div><div class="metric-body"><div class="m-label">存储用量</div><div class="m-row"><span class="m-num">{{ storagePercent }}</span><span class="m-unit">%</span><span class="m-note mute">{{ formatBytes(stats.storageUsedBytes) }} / {{ formatBytes(stats.storageQuotaBytes) }}</span></div></div></div>
    </section>
    <div class="page-grid">
      <section class="panel panel-flush">
        <div class="panel-head">
          <div><div class="panel-title">最近的二维码</div><div class="panel-sub" style="margin-top:5px;padding-left:11px">按最近更新排序，点击任意一条可查看详情</div></div>
          <button class="btn btn-ghost btn-sm" type="button" @click="router.push('/qrcodes')">查看全部 <SvgIcon name="arrow-right" /></button>
        </div>
        <div v-if="loading" class="group-list" aria-label="正在加载最近二维码" aria-busy="true">
          <div v-for="n in 4" :key="n" class="recent-row sk-recent" aria-hidden="true">
            <span class="mini-qr sk-mini"></span>
            <span class="recent-main sk-lines"><span class="sk-line sk-w-70"></span><span class="sk-line sk-w-45"></span></span>
            <span class="sk-line sk-w-12"></span>
          </div>
        </div>
        <div v-else-if="!recent.length" class="empty-state" style="border:none;margin:0;background:none">
          <div class="empty-mark"><SvgIcon name="qr" /></div>
          <h3>还没有二维码</h3>
          <p>创建或加入一个群组后，就可以在二维码管理里生成链接、文本、图片和群组邀请二维码。</p>
          <button class="btn btn-signal" type="button" @click="router.push('/qrcodes')"><SvgIcon name="plus" />去创建二维码</button>
        </div>
        <div v-else class="group-list">
          <button v-for="qr in recent" :key="qr.id" class="recent-row" type="button" style="width:100%;border-left:none;border-right:none;border-bottom:none;background:none;text-align:left" @click="openQr(qr)">
            <span class="mini-qr"><img :src="qr.qrImageUrl" :alt="qr.title + ' 二维码'" loading="lazy" /></span>
            <span class="recent-main"><span class="recent-title" style="display:block">{{ qr.title }}</span><span class="recent-meta"><span>{{ typeMeta(qr.type).label }}</span><span>·</span><span>{{ qr.groupName }}</span><span>·</span><span>{{ formatShort(qr.updatedAt) }}</span></span></span>
            <span class="recent-right">{{ qr.scanCount }} 次<small>累计扫码</small></span>
          </button>
        </div>
      </section>
      <div class="settings-stack">
        <section class="panel">
          <div class="panel-head"><div class="panel-title">快速开始</div></div>
          <div class="quick-actions">
            <button class="quick-action" type="button" @click="goCreateQr"><span class="qa-icon"><SvgIcon name="qr" /></span><span><b>新建二维码</b><span>把链接、文本或图片做成二维码</span></span><SvgIcon name="arrow-right" class="arrow" /></button>
            <button class="quick-action" type="button" @click="router.push({ name: 'groups', query: { create: '1' } })"><span class="qa-icon"><SvgIcon name="users" /></span><span><b>创建群组</b><span>建立一个新的分享空间并邀请成员</span></span><SvgIcon name="arrow-right" class="arrow" /></button>
            <button class="quick-action" type="button" @click="router.push({ name: 'join' })"><span class="qa-icon"><SvgIcon name="scan" /></span><span><b>加入群组</b><span>输入邀请码或粘贴邀请链接</span></span><SvgIcon name="arrow-right" class="arrow" /></button>
          </div>
        </section>
        <section class="panel">
          <div class="panel-head"><div class="panel-title">当前群组</div><button v-if="groupStore.groups.length" class="text-btn" type="button" @click="router.push('/groups')">切换群组</button></div>
          <div v-if="groupStore.currentGroup" class="current-group-box">
            <div class="cgb-label">正在使用</div>
            <div class="cgb-name">{{ groupStore.currentGroup.name }}</div>
            <div class="cgb-desc">{{ groupStore.currentGroup.description || '这个群组还没有填写简介。' }}</div>
            <div class="cgb-meta"><span><b>{{ groupStore.currentGroup.memberCount }}</b>位成员</span><span><b>{{ groupStore.currentGroup.qrCount }}</b>个二维码</span></div>
            <button class="btn btn-dark btn-sm" type="button" style="margin-top:14px;position:relative;z-index:1" @click="router.push('/qrcodes')">进入二维码管理 <SvgIcon name="arrow-right" /></button>
          </div>
          <div v-else class="current-group-box">
            <div class="cgb-label">还没有群组</div>
            <div class="cgb-name">先创建一个群组吧</div>
            <div class="cgb-desc">群组是二维码的归属单位，你可以为团队、社团或兴趣小组分别建立群组，并把二维码集中管理。</div>
            <button class="btn btn-signal btn-sm" type="button" style="position:relative;z-index:1" @click="router.push({ name: 'groups', query: { create: '1' } })"><SvgIcon name="plus" />创建群组</button>
          </div>
        </section>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import SvgIcon from '../components/SvgIcon.vue'
import { qrApi, typeMeta } from '../api'
import { useGroupStore } from '../stores/group'
import { formatBytes, formatShort, pad } from '../utils/format'

const router = useRouter()
const groupStore = useGroupStore()
const loading = ref(true)
const recent = ref([])
const stats = reactive({ activeGroups: 0, totalQrCodes: 0, totalScans: 0, scansToday: 0, storageUsedBytes: 0, storageQuotaBytes: 1 })

function two(n) { const v = Number(n) || 0; return v >= 0 && v < 100 ? pad(v) : String(v) }
const storagePercent = computed(() => {
  const q = Number(stats.storageQuotaBytes) || 0
  if (!q) return 0
  const p = Math.round((Number(stats.storageUsedBytes) || 0) / q * 100)
  return Math.min(100, Math.max(0, p))
})

async function load() {
  loading.value = true
  try {
    const [s, page] = await Promise.all([qrApi.stats(), qrApi.list({ page: 0, size: 6, sort: 'recent' })])
    Object.assign(stats, s)
    recent.value = page?.items || []
  } catch (e) { if (e.status !== 401) ElMessage.error(e.message || '数据加载失败') }
  finally { loading.value = false }
}

function openQr(qr) {
  groupStore.setCurrentGroup(qr.groupId)
  router.push({ name: 'qrcodes', query: { select: String(qr.id) } })
}
function goCreateQr() {
  if (!groupStore.groups.length) { router.push({ name: 'groups', query: { create: '1' } }); ElMessage.info('请先创建一个群组，再新建二维码'); return }
  router.push({ name: 'qrcodes', query: { create: '1' } })
}

onMounted(async () => {
  try { await groupStore.refresh() } catch (e) { /* 侧栏已提示 */ }
  await load()
})
</script>
