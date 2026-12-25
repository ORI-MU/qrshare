<template>
  <div class="page-body">
    <section class="hero">
      <span class="hero-ghost" aria-hidden="true">QR VAULT</span>
      <h1><span class="br">[</span>二维码库<span class="br">]</span></h1>
    </section>
    <div class="reg-strip" aria-hidden="true"><i class="m"></i><i class="c"></i><i class="y"></i><i class="line"></i></div>

    <div v-if="groupStore.loading && !groupStore.groups.length" class="empty-state">
      <span class="pg-info">正在加载群组信息…</span>
    </div>
    <div v-else-if="!groupStore.groups.length" class="empty-state">
      <div class="empty-mark"><SvgIcon name="users" /></div>
      <h3>先创建一个群组</h3>
      <p>二维码属于群组。创建你的第一个群组后，系统会自动生成群组邀请二维码，你也可以继续添加链接、文本和图片二维码。</p>
      <button class="btn btn-signal" type="button" @click="router.push({ name: 'groups', query: { create: '1' } })"><SvgIcon name="plus" />创建群组</button>
    </div>

    <template v-else>
      <div class="toolbar" style="margin-top:10px">
        <div class="toolbar-left">
          <label class="select-inline" for="vault-group">当前群组
            <select id="vault-group" :value="groupStore.currentGroupId" @change="onSelectGroup">
              <option v-for="g in groupStore.groups" :key="g.id" :value="g.id">{{ g.name }}</option>
            </select>
          </label>
          <span v-if="currentGroup" class="pg-info">群主 <b style="font-family:var(--f-sans);font-weight:700">{{ currentGroup.ownerName || '—' }}</b> · 邀请码 <b>{{ currentGroup.inviteCode }}</b> · 今日扫码 <b>{{ stats?.scansToday ?? '—' }}</b></span>
        </div>
        <div class="toolbar-right">
          <button class="btn btn-ghost btn-sm" type="button" :disabled="loading" @click="loadAll"><SvgIcon name="refresh" :class="{ spin: loading }" />刷新</button>
        </div>
      </div>

      <div class="workspace">
        <div class="vault">
          <div class="vault-bar">
            <div class="tabs" role="tablist" aria-label="二维码分类">
              <button v-for="t in typeTabs" :key="t.key" class="tab" :class="{ active: filters.type === t.key }" type="button" role="tab" :aria-selected="filters.type === t.key" @click="setType(t.key)">{{ t.label }} <b>{{ tabCount(t.key) }}</b></button>
            </div>
            <div class="vault-tools">
              <label class="sort">排序
                <select v-model="filters.sort" aria-label="排序方式" @change="onSortChange">
                  <option value="recent">最近更新</option>
                  <option value="created">最新创建</option>
                  <option value="scans">扫码最多</option>
                </select>
              </label>
              <button class="new-btn" type="button" :disabled="!groupStore.currentGroupId" @click="openCreate"><SvgIcon name="plus" />新建二维码</button>
            </div>
          </div>

          <div v-if="filters.keyword" class="filter-note">
            <span>搜索关键词 <b>「{{ filters.keyword }}」</b> · 共找到 <b>{{ total }}</b> 个结果</span>
            <button type="button" @click="clearKeyword"><SvgIcon name="close" />清除搜索</button>
          </div>

          <div v-if="loading" class="grid" aria-label="正在加载二维码" aria-busy="true">
            <div v-for="n in 8" :key="n" class="skeleton-tile sk-qr" aria-hidden="true">
              <div class="sk-top"><span class="sk-line sk-w-30"></span><span class="sk-line sk-w-18"></span></div>
              <div class="sk-mid"><span class="sk-thumb"></span><div class="sk-lines"><span class="sk-line sk-w-85 tall"></span><span class="sk-line sk-w-55"></span><span class="sk-line sk-w-35"></span></div></div>
              <div class="sk-bottom"><span class="sk-line sk-w-25"></span><span class="sk-line sk-w-18"></span></div>
            </div>
          </div>
          <div v-else-if="error" class="empty-state">
            <div class="empty-mark"><SvgIcon name="alert" /></div>
            <h3>二维码加载失败</h3>
            <p>{{ error }}</p>
            <button class="btn btn-ghost" type="button" @click="loadAll"><SvgIcon name="refresh" />重试</button>
          </div>
          <div v-else-if="!items.length" class="empty-state">
            <div class="empty-mark"><SvgIcon name="qr" /></div>
            <template v-if="filters.keyword || filters.type !== 'ALL'">
              <h3>没有找到符合条件的二维码</h3>
              <p>可以换一个关键词或分类；也可以清除筛选条件，查看这个群组的全部二维码。</p>
              <button class="btn btn-ghost" type="button" @click="clearFilters"><SvgIcon name="close" />清除筛选条件</button>
            </template>
            <template v-else>
              <h3>这个群组还没有二维码</h3>
              <p>新建一个二维码，把链接、文本或图片分享给群组里的同伴；群组邀请二维码会在创建群组时自动生成。</p>
              <button class="btn btn-signal" type="button" @click="openCreate"><SvgIcon name="plus" />新建第一个二维码</button>
            </template>
          </div>
          <template v-else>
            <div class="grid">
              <button v-for="qr in items" :key="qr.id" class="tile" :class="['type-' + typeMeta(qr.type).cls, { selected: selected?.id === qr.id }]" type="button" @click="selectQr(qr)">
                <template v-if="selected?.id === qr.id"><i class="corner tl"></i><i class="corner tr"></i><i class="corner bl"></i><i class="corner br"></i></template>
                <div class="tile-top">
                  <div class="tile-type"><span v-if="isNew(qr)" class="new-tag">NEW</span><span>// {{ typeMeta(qr.type).label }}</span></div>
                  <span class="file-id">{{ fileNo(qr) }}</span>
                </div>
                <div class="tile-mid">
                  <div class="qr-thumb"><img :src="qrImage(qr)" :alt="qr.title + ' 的二维码'" loading="eager" decoding="sync" draggable="false" /></div>
                  <div class="tinfo">
                    <div class="t-title" :title="qr.title">{{ qr.title }}</div>
                    <div class="t-meta">
                      <div class="t-group"><SvgIcon name="users" /><span>{{ qr.groupName }}</span></div>
                      <div class="t-scans"><span class="s-label">SCANS</span><b>{{ qr.scanCount }}</b></div>
                    </div>
                  </div>
                </div>
                <div class="tile-bottom">
                  <span class="t-status" :class="{ off: !statusInfo(qr).active }"><i></i>{{ statusInfo(qr).label }}</span>
                  <span class="t-updated">{{ formatShort(qr.updatedAt) }}</span>
                </div>
              </button>
            </div>
            <div class="pager">
              <div class="pg-info">显示 <b>{{ rangeStart }}–{{ rangeEnd }}</b> / 共 <b>{{ total }}</b> 个二维码</div>
              <div class="pg-btns">
                <button class="pg-btn" type="button" aria-label="上一页" :disabled="page <= 0" @click="goPage(page - 1)"><SvgIcon name="left" /></button>
                <template v-for="(p, idx) in pageItems" :key="idx">
                  <span v-if="p === '...'" class="pg-btn dots">···</span>
                  <button v-else class="pg-btn" :class="{ active: p === page }" type="button" @click="goPage(p)">{{ pad(p + 1) }}</button>
                </template>
                <button class="pg-btn" type="button" aria-label="下一页" :disabled="page >= totalPages - 1" @click="goPage(page + 1)"><SvgIcon name="right" /></button>
                <span class="pg-ratio">PAGE {{ pad(page + 1) }} / {{ pad(totalPages) }}</span>
              </div>
            </div>
          </template>
        </div>

        <aside class="detail" aria-label="二维码详情">
          <div class="detail-head"><b>二维码详情</b><span class="en">QR DETAIL // {{ selected ? fileNo(selected) : '——' }}</span></div>
          <div v-if="!selected" class="detail-empty">
            <SvgIcon name="qr" />
            <b>选择一个二维码</b>
            <span>点击左侧卡片查看二维码图片、分享链接和详细信息。</span>
          </div>
          <div v-else class="detail-body">
            <div class="d-top">
              <span class="d-file">// FILE NO. QR-{{ fileNo(selected) }}</span>
              <span class="d-status" :class="{ off: !statusInfo(selected).active }"><i></i>{{ statusInfo(selected).label }}</span>
            </div>
            <div class="qr-stage">
              <div class="tick-ring"></div>
              <div class="ring-arc"></div>
              <div class="ring-inner"></div>
              <div class="qr-box"><img :src="qrImage(selected)" :alt="selected.title + ' 的二维码'" draggable="false" /></div>
              <i class="qr-corner tl"></i><i class="qr-corner tr"></i><i class="qr-corner bl"></i><i class="qr-corner br"></i>
              <div class="scan-hint">SCAN TO OPEN // <b>扫码打开{{ typeMeta(selected.type).label }}</b></div>
            </div>
            <div class="d-title-row">
              <div class="d-title" :title="selected.title">{{ selected.title }}</div>
              <span class="type-chip" :class="'type-' + typeMeta(selected.type).cls">{{ typeMeta(selected.type).label }}</span>
            </div>
            <div v-if="selected.description" class="d-desc" :title="selected.description">{{ selected.description }}</div>
            <div class="fields">
              <div class="field"><span class="k">所属群组</span><span class="v">{{ selected.groupName }}<span class="grp-id">GROUP-{{ pad(selected.groupId) }}</span></span></div>
              <div class="field"><span class="k">创建者</span><span class="v">{{ selected.creatorName || '—' }}</span></div>
              <div class="field"><span class="k">创建时间</span><span class="v num">{{ formatDateTime(selected.createdAt) }}</span></div>
              <div class="field"><span class="k">有效期</span><span class="v">{{ selected.expiresAt ? formatDateTime(selected.expiresAt) + ' 到期' : '永久有效' }}</span></div>
              <div class="field"><span class="k">累计扫码</span><span class="v num">{{ selected.scanCount }} <em>次</em></span></div>
            </div>
            <div class="d-actions">
              <button class="btn-copy" type="button" @click="copyShare(selected)"><SvgIcon name="copy" />复制分享链接</button>
              <button class="btn-iconn" type="button" title="下载二维码图片" aria-label="下载二维码图片" @click="downloadQr(selected)"><SvgIcon name="download" /></button>
              <button v-if="canEdit(selected)" class="btn-iconn" type="button" title="编辑二维码" aria-label="编辑二维码" @click="openEdit(selected)"><SvgIcon name="edit" /></button>
              <button v-if="canEdit(selected) && selected.type !== 'INVITE'" class="btn-iconn" type="button" title="删除二维码" aria-label="删除二维码" :disabled="deletingId === selected.id" @click="removeQr(selected)"><SvgIcon name="trash" /></button>
            </div>
            <div class="d-foot"><span>LINK <b>{{ shortLink(selected) }}</b></span><span>UPDATED {{ formatShort(selected.updatedAt) }}</span></div>
          </div>
        </aside>
      </div>
    </template>

    <el-dialog v-model="dialogOpen" :title="editing ? '编辑二维码' : '新建二维码'" width="580px" class="app-dialog" append-to-body :close-on-click-modal="false" :close-on-press-escape="!saving" :show-close="!saving">
      <form class="dialog-form" novalidate @submit.prevent="submitQr">
        <div v-if="formError" class="form-error" role="alert">{{ formError }}</div>
        <div v-if="editing" class="form-hint">所属群组：<b style="color:var(--ink-2)">{{ editing.groupName }}</b> · 类型：<b style="color:var(--ink-2)">{{ typeMeta(form.type).label }}</b>（创建后不可修改类型）</div>
        <div v-else-if="groupStore.groups.length > 1" class="form-field">
          <label for="qr-group">所属群组</label>
          <select id="qr-group" v-model="form.groupId" class="input">
            <option v-for="g in groupStore.groups" :key="g.id" :value="g.id">{{ g.name }}</option>
          </select>
        </div>
        <template v-if="!editing">
          <div class="form-field">
            <span class="form-label">二维码类型</span>
            <div class="type-options" role="radiogroup" aria-label="二维码类型">
              <button v-for="t in createTypes" :key="t.key" class="type-option" :class="{ active: form.type === t.key }" type="button" role="radio" :aria-checked="form.type === t.key" @click="setFormType(t.key)">
                <SvgIcon :name="t.icon" /><b>{{ t.label }}</b><span>{{ t.hint }}</span>
              </button>
            </div>
          </div>
        </template>
        <div class="form-field">
          <label for="qr-title">标题 <small>{{ form.title.length }} / 60</small></label>
          <input id="qr-title" v-model="form.title" class="input" maxlength="60" placeholder="例如：设计规范文档、每周例会入口" autocomplete="off" />
        </div>
        <div class="form-field">
          <label for="qr-desc">描述 <small>{{ form.description.length }} / 200（选填）</small></label>
          <textarea id="qr-desc" v-model="form.description" class="input" rows="2" maxlength="200" placeholder="简单说明这个二维码的用途，方便群组成员了解"></textarea>
        </div>
        <template v-if="form.type !== 'INVITE'">
          <div v-if="form.type === 'LINK'" class="form-field">
            <label for="qr-content">跳转链接 <small>以 http:// 或 https:// 开头</small></label>
            <input id="qr-content" v-model.trim="form.content" class="input" type="url" maxlength="2000" placeholder="https://example.com/..." autocomplete="off" />
          </div>
          <div v-else-if="form.type === 'TEXT'" class="form-field">
            <label for="qr-content">文本内容 <small>{{ form.content.length }} / 5000</small></label>
            <textarea id="qr-content" v-model="form.content" class="input" rows="5" maxlength="5000" placeholder="输入要分享的文字内容，扫码后可以直接查看"></textarea>
          </div>
          <div v-else-if="form.type === 'IMAGE'" class="form-field">
            <span class="form-label">图片 <small>PNG / JPG / GIF / WebP，单张不超过 5 MB</small></span>
            <div v-if="form.content" class="upload-preview">
              <img :src="form.content" alt="已上传图片预览" />
              <div class="upload-preview-info">
                <b>{{ uploadName || '已上传的图片' }}</b>
                <span>{{ uploadInfo || '图片已就绪，保存后即可生成二维码。' }}</span>
              </div>
              <div class="upload-preview-actions">
                <label class="text-btn" style="cursor:pointer">更换图片<input type="file" accept="image/png,image/jpeg,image/gif,image/webp" style="display:none" :disabled="uploadingImage" @change="onPickImage" /></label>
                <button type="button" :disabled="uploadingImage" @click="clearImage">移除图片</button>
              </div>
            </div>
            <div v-else class="upload-zone">
              <input type="file" accept="image/png,image/jpeg,image/gif,image/webp" :disabled="uploadingImage" @change="onPickImage" />
              <SvgIcon name="upload" :class="{ spin: uploadingImage }" />
              <b>{{ uploadingImage ? '正在上传图片…' : '点击选择图片上传' }}</b>
              <small>图片会先上传到服务器，保存二维码后可通过扫码查看原图</small>
            </div>
          </div>
        </template>
        <div v-if="form.type === 'INVITE'" class="form-hint">这是群组保留的邀请二维码：只能修改标题和描述，不能修改或停用邀请内容，也不能删除。</div>
        <div v-if="editing && form.type !== 'INVITE'" class="form-field">
          <label for="qr-status">状态 <small>停用后，扫码将提示二维码已停用</small></label>
          <select id="qr-status" v-model="form.status" class="input">
            <option value="ACTIVE">启用</option>
            <option value="DISABLED">停用</option>
          </select>
        </div>
        <div v-if="form.type !== 'INVITE'" class="form-field">
          <span class="form-label">有效期 <small>过期后扫码将提示二维码已过期</small></span>
          <div class="expiry-row">
            <select v-model="expiryMode" aria-label="有效期选项">
              <option value="never">永久有效</option>
              <option value="1d">1 天后到期</option>
              <option value="7d">7 天后到期</option>
              <option value="30d">30 天后到期</option>
              <option value="custom">自定义到期时间</option>
            </select>
            <input v-if="expiryMode === 'custom'" v-model="expiryAt" type="datetime-local" aria-label="自定义到期时间" />
          </div>
          <div v-if="expiryMode !== 'never' && expiryMode !== 'custom'" class="form-hint">到期时间将从保存那一刻开始计算，保存后仍可在编辑中修改。</div>
        </div>
      </form>
      <template #footer>
        <div class="dialog-footer">
          <button class="btn btn-ghost" type="button" :disabled="saving" @click="dialogOpen = false">取消</button>
          <button class="btn btn-signal" type="button" :disabled="saving || uploadingImage" @click="submitQr"><SvgIcon v-if="saving" name="refresh" class="spin" />{{ saving ? '正在保存…' : (editing ? '保存修改' : '创建二维码') }}</button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import SvgIcon from '../components/SvgIcon.vue'
import { publicApi, qrApi, typeMeta } from '../api'
import { useAuthStore } from '../stores/auth'
import { useGroupStore } from '../stores/group'
import { copyText, formatBytes, formatDateTime, formatShort, pad, qrStatus, toDatetimeLocal } from '../utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const groupStore = useGroupStore()
const size = 12

const typeTabs = [
  { key: 'ALL', label: '全部' },
  { key: 'INVITE', label: '群组邀请' },
  { key: 'LINK', label: '链接' },
  { key: 'TEXT', label: '文本' },
  { key: 'IMAGE', label: '图片' }
]
const createTypes = [
  { key: 'LINK', label: '链接', icon: 'link', hint: '跳转到指定网页' },
  { key: 'TEXT', label: '文本', icon: 'text', hint: '展示一段文字' },
  { key: 'IMAGE', label: '图片', icon: 'image', hint: '展示上传的图片' }
]

const items = ref([])
const total = ref(0)
const totalPages = ref(1)
const page = ref(0)
const stats = ref(null)
const loading = ref(false)
const error = ref('')
const selected = ref(null)
const deletingId = ref(null)
let pendingSelectId = null
let requestSeq = 0

const filters = reactive({
  type: 'ALL',
  keyword: String(route.query.keyword || ''),
  sort: 'recent'
})
const currentGroup = computed(() => groupStore.currentGroup)

function typeCount(key) { return stats.value?.typeCounts?.[key] ?? null }
function tabCount(key) { const v = typeCount(key); return v === null ? '—' : v }
function tabCountAll() { return stats.value ? (stats.value.typeCounts?.ALL ?? stats.value.totalQrCodes ?? 0) : '—' }
function tabCountAny(key) { return key === 'ALL' ? tabCountAll() : tabCount(key) }
function statusInfo(qr) { return qrStatus(qr) }
function fileNo(qr) { return `${pad(qr.groupId)}·${pad(qr.id, 3)}` }
function isNew(qr) { const t = new Date(qr.createdAt).getTime(); return Number.isFinite(t) && Date.now() - t < 24 * 60 * 60 * 1000 }
function qrImage(qr) { return publicApi.qrImageUrl(qr.shareToken, 720) }
function shortLink(qr) { const link = qr.shareUrl || `${window.location.origin}/s/${qr.shareToken}`; return String(link).replace(/^https?:\/\//, '') }
function canEdit(qr) { const role = groupStore.groups.find((g) => g.id === qr.groupId)?.role; return qr.creatorId === auth.user?.id || role === 'OWNER' }

const rangeStart = computed(() => total.value ? pad(page.value * size + 1) : '00')
const rangeEnd = computed(() => total.value ? pad(Math.min(total.value, (page.value + 1) * size)) : '00')
const pageItems = computed(() => {
  const n = totalPages.value
  if (n <= 7) return Array.from({ length: n }, (_, i) => i)
  const out = [0]
  const start = Math.max(1, page.value - 1)
  const end = Math.min(n - 2, page.value + 1)
  if (start > 1) out.push('...')
  for (let i = start; i <= end; i++) out.push(i)
  if (end < n - 2) out.push('...')
  out.push(n - 1)
  return out
})

async function loadAll() {
  if (!groupStore.groups.length || !groupStore.currentGroupId) { items.value = []; total.value = 0; totalPages.value = 1; selected.value = null; stats.value = null; return }
  const gid = groupStore.currentGroupId
  const seq = ++requestSeq
  loading.value = true; error.value = ''
  const params = { groupId: gid, sort: filters.sort, page: page.value, size }
  const type = filters.type === 'ALL' ? undefined : filters.type
  const keyword = filters.keyword.trim()
  if (type) params.type = type
  if (keyword) params.keyword = keyword
  try {
    const [listRes, statsRes] = await Promise.all([
      qrApi.list(params),
      qrApi.stats({ groupId: gid }).catch(() => null)
    ])
    if (seq !== requestSeq) return
    const list = Array.isArray(listRes?.items) ? listRes.items : []
    const count = Number(listRes?.total) || 0
    const pages = Math.max(1, Number(listRes?.totalPages) || Math.ceil(count / size))
    if (statsRes) stats.value = statsRes
    if (count > 0 && !list.length && page.value > 0) { page.value = pages - 1; return loadAll() }
    items.value = list; total.value = count; totalPages.value = pages; page.value = Number(listRes?.page) || 0
    const keepId = pendingSelectId ?? selected.value?.id
    const found = list.find((q) => q.id === keepId)
    selected.value = found || list[0] || null
    pendingSelectId = null
  } catch (e) {
    if (seq !== requestSeq || e.status === 401) return
    error.value = e.message || '二维码加载失败，请稍后再试'
    items.value = []; selected.value = null
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

function selectQr(qr) { selected.value = qr }
function setType(key) { if (filters.type === key) return; filters.type = key; page.value = 0; selected.value = null; loadAll() }
function onSortChange() { page.value = 0; selected.value = null; loadAll() }
function goPage(p) { if (p < 0 || p > totalPages.value - 1 || p === page.value) return; page.value = p; selected.value = null; loadAll() }
function onSelectGroup(e) { groupStore.setCurrentGroup(Number(e.target.value)); page.value = 0; selected.value = null; pendingSelectId = null; loadAll() }
function clearKeyword() { filters.keyword = ''; page.value = 0; if (route.query.keyword) router.replace({ name: 'qrcodes' }); loadAll() }
function clearFilters() { filters.type = 'ALL'; filters.keyword = ''; page.value = 0; if (route.query.keyword) router.replace({ name: 'qrcodes' }); loadAll() }

watch(() => route.query.keyword, (v) => {
  const next = String(v || '')
  if (next === filters.keyword) return
  filters.keyword = next; page.value = 0; selected.value = null
  if (groupStore.groups.length) loadAll()
})

async function copyShare(qr) {
  const link = qr.shareUrl || `${window.location.origin}/s/${qr.shareToken}`
  const ok = await copyText(link)
  ok ? ElMessage.success('分享链接已复制，可以发给群组成员了') : ElMessage.error('复制失败，请手动复制链接')
}

async function downloadQr(qr) {
  try {
    const res = await fetch(qrImage(qr), { cache: 'no-store' })
    if (!res.ok) throw new Error('二维码图片下载失败')
    const blob = await res.blob()
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `${String(qr.title || '二维码').replace(/[\\/:*?"<>|]/g, '_')}-二维码.png`
    document.body.appendChild(a); a.click(); a.remove()
    setTimeout(() => URL.revokeObjectURL(url), 1500)
    ElMessage.success('二维码图片已开始下载')
  } catch (e) { ElMessage.error(e.message || '下载失败，请稍后再试') }
}

async function removeQr(qr) {
  try {
    await ElMessageBox.confirm(`确定要删除二维码「${qr.title}」吗？删除后分享链接和二维码图片都会失效，且无法恢复。`, '删除二维码', { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' })
  } catch (e) { return }
  deletingId.value = qr.id
  try {
    await qrApi.remove(qr.id)
    if (selected.value?.id === qr.id) selected.value = null
    ElMessage.success('二维码已删除')
    await Promise.all([loadAll(), groupStore.refresh()])
  } catch (e) { ElMessage.error(e.message || '删除失败，请稍后再试') }
  finally { deletingId.value = null }
}

// ---------- 新建 / 编辑 ----------
const dialogOpen = ref(false)
const editing = ref(null)
const saving = ref(false)
const uploadingImage = ref(false)
const formError = ref('')
const uploadName = ref('')
const uploadInfo = ref('')
const expiryMode = ref('never')
const expiryAt = ref('')
const form = reactive({ groupId: null, type: 'LINK', title: '', description: '', content: '', status: 'ACTIVE' })

function resetForm() {
  formError.value = ''; uploadName.value = ''; uploadInfo.value = ''; expiryMode.value = 'never'; expiryAt.value = ''; uploadingImage.value = false
}
function openCreate() {
  if (!groupStore.currentGroupId) { ElMessage.warning('请先选择或创建一个群组'); return }
  editing.value = null
  form.groupId = groupStore.currentGroupId; form.type = 'LINK'; form.title = ''; form.description = ''; form.content = ''; form.status = 'ACTIVE'
  resetForm(); dialogOpen.value = true
}
function openEdit(qr) {
  editing.value = qr
  form.groupId = qr.groupId; form.type = qr.type; form.title = qr.title || ''; form.description = qr.description || ''; form.content = qr.content || ''; form.status = qr.status === 'DISABLED' ? 'DISABLED' : 'ACTIVE'
  resetForm()
  if (qr.type === 'IMAGE') { uploadName.value = '当前图片'; uploadInfo.value = '如需更换，请点击左侧「更换图片」重新选择文件。' }
  if (qr.type !== 'INVITE' && qr.expiresAt) { expiryMode.value = 'custom'; expiryAt.value = toDatetimeLocal(qr.expiresAt) }
  dialogOpen.value = true
}
function setFormType(key) { if (form.type === key) return; form.type = key; form.content = ''; uploadName.value = ''; uploadInfo.value = ''; formError.value = '' }
function clearImage() { form.content = ''; uploadName.value = ''; uploadInfo.value = '' }

async function onPickImage(e) {
  const input = e.target
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  const allowed = ['image/png', 'image/jpeg', 'image/gif', 'image/webp']
  if (!allowed.includes(file.type)) { ElMessage.warning('仅支持 PNG、JPG、GIF、WebP 格式的图片'); return }
  if (file.size > 5 * 1024 * 1024) { ElMessage.warning('图片大小不能超过 5 MB'); return }
  uploadingImage.value = true
  try {
    const res = await qrApi.uploadImage(file)
    form.content = res.url; uploadName.value = file.name; uploadInfo.value = `${formatBytes(res.size || file.size)} · 上传成功`
  } catch (e) { ElMessage.error(e.message || '图片上传失败，请重试') }
  finally { uploadingImage.value = false }
}

function computeExpiry() {
  if (expiryMode.value === 'never') return null
  if (expiryMode.value === 'custom') {
    if (!expiryAt.value) throw new Error('请选择自定义到期时间')
    const d = new Date(expiryAt.value)
    if (Number.isNaN(d.getTime())) throw new Error('到期时间格式不正确')
    if (d.getTime() <= Date.now()) throw new Error('到期时间需要晚于当前时间')
    return d.toISOString()
  }
  const days = { '1d': 1, '7d': 7, '30d': 30 }[expiryMode.value] || 0
  if (!days) throw new Error('请选择有效期')
  return new Date(Date.now() + days * 24 * 60 * 60 * 1000).toISOString()
}

async function submitQr() {
  if (saving.value || uploadingImage.value) return
  formError.value = ''
  const title = form.title.trim()
  const description = form.description.trim()
  if (!title) { formError.value = '标题不能为空'; return }
  if (title.length > 60) { formError.value = '标题最多 60 个字符'; return }
  if (description.length > 200) { formError.value = '描述最多 200 个字符'; return }
  const isInvite = form.type === 'INVITE'
  try {
    if (editing.value && isInvite) {
      saving.value = true
      const updated = await qrApi.update(editing.value.id, { title, description })
      pendingSelectId = updated.id; dialogOpen.value = false; ElMessage.success('二维码信息已更新')
      await loadAll(); return
    }
    let content = form.content.trim()
    if (form.type === 'LINK') {
      if (!content) throw new Error('请填写跳转链接')
      let url
      try { url = new URL(content) } catch (e) { throw new Error('链接需要以 http:// 或 https:// 开头') }
      if (!['http:', 'https:'].includes(url.protocol) || !url.hostname) throw new Error('链接需要以 http:// 或 https:// 开头')
      if (content.length > 2000) throw new Error('链接最多 2000 个字符')
    } else if (form.type === 'TEXT') {
      if (!content) throw new Error('请填写文本内容')
      if (content.length > 5000) throw new Error('文本内容不能超过 5000 个字符')
    } else if (form.type === 'IMAGE') {
      if (!content) throw new Error('请先上传图片')
    } else { throw new Error('请选择二维码类型') }
    let expiresAt = null
    try { expiresAt = computeExpiry() } catch (e) { throw new Error(e.message) }
    saving.value = true
    if (editing.value) {
      const updated = await qrApi.update(editing.value.id, { title, description, content, status: form.status, neverExpires: expiresAt === null, expiresAt })
      pendingSelectId = updated.id; dialogOpen.value = false; ElMessage.success('二维码信息已更新')
      await loadAll()
    } else {
      if (!form.groupId) throw new Error('请选择所属群组')
      const created = await qrApi.create({ groupId: Number(form.groupId), title, description, type: form.type, content, expiresAt })
      filters.type = 'ALL'; filters.keyword = ''; page.value = 0; pendingSelectId = created.id
      if (route.query.keyword) router.replace({ name: 'qrcodes' })
      dialogOpen.value = false; ElMessage.success('二维码已创建，可以复制链接或下载图片了')
      await Promise.all([loadAll(), groupStore.refresh()])
    }
  } catch (e) {
    formError.value = e.message || '保存失败，请稍后再试'
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  try { await groupStore.refresh() }
  catch (e) { if (e.status !== 401) error.value = e.message || '群组信息加载失败' }
  if (!groupStore.groups.length) return
  const directId = Number(route.query.select) || null
  if (directId) {
    try {
      const qr = await qrApi.get(directId)
      if (qr.groupId !== groupStore.currentGroupId) groupStore.setCurrentGroup(qr.groupId)
      pendingSelectId = qr.id
    } catch (e) { /* 二维码不存在时直接展示当前群组列表 */ }
  }
  await nextTick()
  await loadAll()
})
</script>
