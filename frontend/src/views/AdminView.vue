<template>
  <div class="page-body admin-page">
    <section class="hero">
      <span class="hero-ghost" aria-hidden="true">ADMIN</span>
      <h1><span class="br">[</span>管理后台<span class="br">]</span></h1>
    </section>
    <div class="reg-strip" aria-hidden="true"><i class="m"></i><i class="c"></i><i class="y"></i><i class="line"></i></div>
    <p class="admin-lead">全局治理视图：跨群组查看并维护用户、群组、二维码、扫码记录与登录会话。普通账号访问会被拦截。</p>

    <div v-if="overview" class="admin-overview">
      <div class="ov-card"><span class="ov-k">用户账号</span><b class="ov-n">{{ overview.users }}</b><small>其中管理员 {{ overview.admins }} 位</small></div>
      <div class="ov-card"><span class="ov-k">群组</span><b class="ov-n">{{ overview.groups }}</b><small>所有用户的群组合计</small></div>
      <div class="ov-card"><span class="ov-k">二维码</span><b class="ov-n">{{ overview.qrCodes }}</b><small>启用 {{ overview.statusCounts?.ACTIVE ?? 0 }} · 停用 {{ overview.statusCounts?.DISABLED ?? 0 }}</small></div>
      <div class="ov-card"><span class="ov-k">累计扫码</span><b class="ov-n">{{ overview.scans }}</b><small>公开分享页访问记录</small></div>
      <div class="ov-card"><span class="ov-k">登录会话</span><b class="ov-n">{{ overview.activeSessions }}<i>/{{ overview.sessions }}</i></b><small>有效 / 全部会话</small></div>
      <div class="ov-card"><span class="ov-k">存储用量</span><b class="ov-n ov-n-sm">{{ formatBytes(overview.storageUsedBytes) }}</b><small>{{ overview.storageProvider }} · 配额 {{ formatBytes(overview.storageQuotaBytes) }}</small></div>
    </div>

    <section class="panel panel-flush admin-panel">
      <div class="admin-bar">
        <div class="tabs admin-tabs" role="tablist" aria-label="管理模块">
          <button v-for="t in tabs" :key="t.key" class="tab" :class="{ active: activeTab === t.key }" type="button" role="tab" :aria-selected="activeTab === t.key" @click="activeTab = t.key">
            {{ t.label }}<b>{{ t.count }}</b>
          </button>
        </div>
        <div class="admin-actions">
          <label class="admin-search"><SvgIcon name="search" /><input v-model="keyword" type="search" :placeholder="searchPlaceholder" aria-label="筛选当前列表" /></label>
          <button class="btn btn-ghost btn-sm" type="button" :disabled="loading" @click="loadAll"><SvgIcon name="refresh" :class="{ spin: loading }" />刷新</button>
          <button v-if="canCreate" class="btn btn-signal btn-sm" type="button" @click="openCreate"><SvgIcon name="plus" />{{ createLabel }}</button>
        </div>
      </div>

      <div v-if="loading && !loaded" class="admin-loading"><SvgIcon name="refresh" class="spin" />正在加载全局数据…</div>
      <div v-else-if="loadError" class="empty-state admin-error"><h3>加载失败</h3><p>{{ loadError }}</p><button class="btn btn-ghost btn-sm" type="button" @click="loadAll">重试</button></div>
      <template v-else>
        <!-- 用户 -->
        <div v-if="activeTab === 'users'" class="table-wrap">
          <table class="member-table admin-table">
            <thead><tr><th>ID</th><th>用户</th><th>角色</th><th>拥有 / 加入群组</th><th>创建二维码</th><th>会话</th><th>注册时间</th><th style="text-align:right">操作</th></tr></thead>
            <tbody>
              <tr v-if="!pagedList.length"><td colspan="8" class="admin-empty">没有符合条件的用户</td></tr>
              <tr v-for="u in pagedList" :key="u.id">
                <td class="mono">{{ u.id }}</td>
                <td><div class="member-cell"><span class="member-ava">{{ initialOf(u.displayName || u.username) }}</span><div><b>{{ u.displayName || u.username }}<em v-if="u.role === 'ADMIN'" class="admin-me">管理员</em></b><span>@{{ u.username }} · {{ u.email || '未填写邮箱' }}</span></div></div></td>
                <td><span class="role-pill" :class="{ owner: u.role === 'ADMIN' }">{{ u.role === 'ADMIN' ? '管理员' : '普通用户' }}</span></td>
                <td>{{ u.ownedGroups }} / {{ u.groupCount }}</td>
                <td>{{ u.createdQrCodes }}</td>
                <td>{{ u.sessionCount }}</td>
                <td class="mono admin-nowrap">{{ fmtDate(u.createdAt) }}</td>
                <td><div class="table-actions">
                  <button type="button" @click="openEditUser(u)"><SvgIcon name="edit" />编辑</button>
                  <button v-if="u.id !== auth.user?.id" class="danger" type="button" @click="removeUser(u)"><SvgIcon name="trash" />删除</button>
                  <span v-else class="admin-self">当前账号</span>
                </div></td>
              </tr>
            </tbody>
          </table>
        </div>

        <!-- 群组 -->
        <div v-else-if="activeTab === 'groups'" class="table-wrap">
          <table class="member-table admin-table">
            <thead><tr><th>ID</th><th>群组 / 邀请码</th><th>群主</th><th>成员</th><th>二维码</th><th>累计扫码</th><th>创建时间</th><th style="text-align:right">操作</th></tr></thead>
            <tbody>
              <tr v-if="!pagedList.length"><td colspan="8" class="admin-empty">没有符合条件的群组</td></tr>
              <tr v-for="g in pagedList" :key="g.id">
                <td class="mono">{{ g.id }}</td>
                <td><b class="admin-title">{{ g.name }}</b><div class="admin-sub">{{ g.description || '暂无简介' }} · <span class="mono">{{ g.inviteCode }}</span></div></td>
                <td>{{ g.ownerName || '—' }}<div class="admin-sub">@{{ g.ownerUsername || 'unknown' }}（ID {{ g.ownerId ?? '—' }}）</div></td>
                <td>{{ g.memberCount }}</td>
                <td>{{ g.qrCount }}</td>
                <td>{{ g.scanTotal }}</td>
                <td class="mono admin-nowrap">{{ fmtDate(g.createdAt) }}</td>
                <td><div class="table-actions">
                  <button type="button" @click="openGroupDetail(g)"><SvgIcon name="eye" />查看</button>
                  <button type="button" @click="openEditGroup(g)"><SvgIcon name="edit" />编辑</button>
                  <button class="danger" type="button" @click="removeGroup(g)"><SvgIcon name="trash" />删除</button>
                </div></td>
              </tr>
            </tbody>
          </table>
        </div>

        <!-- 二维码 -->
        <div v-else-if="activeTab === 'qrcodes'" class="table-wrap">
          <table class="member-table admin-table admin-qr-table">
            <thead><tr><th>ID</th><th>标题 / 内容</th><th>类型</th><th>所属群组</th><th>创建者</th><th>状态</th><th>扫码</th><th style="text-align:right">操作</th></tr></thead>
            <tbody>
              <tr v-if="!pagedList.length"><td colspan="8" class="admin-empty">没有符合条件的二维码</td></tr>
              <tr v-for="q in pagedList" :key="q.id">
                <td class="mono">{{ q.id }}</td>
                <td><b class="admin-title">{{ q.title }}</b><div class="admin-sub admin-clip">{{ q.description || q.content }}</div></td>
                <td><span class="role-pill admin-type" :class="'type-' + q.type.toLowerCase()">{{ typeMeta(q.type).label }}</span></td>
                <td>{{ q.groupName }}</td>
                <td>{{ q.creatorName || '—' }}</td>
                <td><span class="role-pill" :class="{ owner: q.status === 'ACTIVE' }">{{ q.status === 'ACTIVE' ? '启用' : '停用' }}</span></td>
                <td>{{ q.scanCount }}</td>
                <td><div class="table-actions">
                  <a class="admin-link" :href="q.shareUrl" target="_blank" rel="noopener" title="打开公开分享页"><SvgIcon name="link" />打开</a>
                  <button type="button" @click="openEditQr(q)"><SvgIcon name="edit" />编辑</button>
                  <button v-if="q.type !== 'INVITE'" class="danger" type="button" @click="removeQr(q)"><SvgIcon name="trash" />删除</button>
                  <span v-else class="admin-self">系统保留</span>
                </div></td>
              </tr>
            </tbody>
          </table>
        </div>

        <!-- 扫码记录 -->
        <div v-else-if="activeTab === 'scans'" class="table-wrap">
          <table class="member-table admin-table">
            <thead><tr><th>ID</th><th>扫码时间</th><th>二维码</th><th>所属群组</th><th>类型</th><th>IP 地址</th><th>User-Agent</th></tr></thead>
            <tbody>
              <tr v-if="!pagedList.length"><td colspan="7" class="admin-empty">暂无扫码记录</td></tr>
              <tr v-for="s in pagedList" :key="s.id">
                <td class="mono">{{ s.id }}</td>
                <td class="mono admin-nowrap">{{ fmtDate(s.scannedAt) }}</td>
                <td><b class="admin-title">{{ s.qrTitle }}</b><div class="admin-sub">QR #{{ s.qrCodeId }}</div></td>
                <td>{{ s.groupName }}</td>
                <td><span class="role-pill admin-type" :class="'type-' + s.qrType.toLowerCase()">{{ typeMeta(s.qrType).label }}</span></td>
                <td class="mono">{{ s.ipAddress || '—' }}</td>
                <td class="admin-ua" :title="s.userAgent || ''">{{ s.userAgent || '—' }}</td>
              </tr>
            </tbody>
          </table>
        </div>

        <!-- 会话 -->
        <div v-else class="table-wrap">
          <table class="member-table admin-table">
            <thead><tr><th>ID</th><th>用户</th><th>创建时间</th><th>过期时间</th><th>状态</th><th style="text-align:right">操作</th></tr></thead>
            <tbody>
              <tr v-if="!pagedList.length"><td colspan="6" class="admin-empty">暂无登录会话</td></tr>
              <tr v-for="s in pagedList" :key="s.id">
                <td class="mono">{{ s.id }}</td>
                <td><b class="admin-title">{{ s.displayName || s.username }}</b><div class="admin-sub">@{{ s.username }}（用户 ID {{ s.userId }}）</div></td>
                <td class="mono admin-nowrap">{{ fmtDate(s.createdAt) }}</td>
                <td class="mono admin-nowrap">{{ fmtDate(s.expiresAt) }}</td>
                <td><span class="role-pill" :class="{ owner: s.active }">{{ s.active ? '有效' : '已过期' }}</span></td>
                <td><div class="table-actions"><button class="danger" type="button" @click="revokeSession(s)"><SvgIcon name="close" />{{ s.active ? '强制下线' : '清除记录' }}</button></div></td>
              </tr>
            </tbody>
          </table>
        </div>

        <div class="admin-pager">
          <span class="pg-info">显示 {{ rangeStart }}–{{ rangeEnd }} / 共 {{ currentList.length }} 条{{ keyword ? '（已筛选）' : '' }}</span>
          <div class="admin-pages">
            <button class="btn btn-ghost btn-sm" type="button" :disabled="page <= 1" @click="page--">上一页</button>
            <span class="pg-info">{{ page }} / {{ pageCount }}</span>
            <button class="btn btn-ghost btn-sm" type="button" :disabled="page >= pageCount" @click="page++">下一页</button>
          </div>
        </div>
      </template>
    </section>

    <!-- 用户编辑/新建 -->
    <el-dialog v-model="userDialog.visible" :title="userDialog.mode === 'create' ? '新建用户' : '编辑用户'" width="500px" class="app-dialog" append-to-body :close-on-click-modal="false" @closed="userError = ''">
      <form class="dialog-form" @submit.prevent="submitUser">
        <div v-if="userError" class="form-error" role="alert">{{ userError }}</div>
        <div v-if="userDialog.mode === 'create'" class="form-field">
          <label for="admin-u-username">用户名</label>
          <input id="admin-u-username" v-model="userForm.username" class="input" maxlength="20" placeholder="3-20 位字母、数字或下划线" autocomplete="off" />
        </div>
        <div v-else class="form-hint">登录名 @{{ userForm.username }}（用户名创建后不可修改）</div>
        <div class="form-field"><label for="admin-u-name">昵称</label><input id="admin-u-name" v-model="userForm.displayName" class="input" maxlength="30" placeholder="展示名称" /></div>
        <div class="form-field"><label for="admin-u-email">邮箱 <small>选填</small></label><input id="admin-u-email" v-model="userForm.email" class="input" type="email" maxlength="100" placeholder="name@example.com" /></div>
        <div class="form-field"><label for="admin-u-role">角色</label>
          <select id="admin-u-role" v-model="userForm.role" class="input"><option value="USER">普通用户</option><option value="ADMIN">管理员（可进入管理后台）</option></select>
        </div>
        <div class="form-field"><label for="admin-u-pwd">{{ userDialog.mode === 'create' ? '密码' : '新密码（留空则不修改）' }}</label><input id="admin-u-pwd" v-model="userForm.password" class="input" type="password" maxlength="64" autocomplete="new-password" :placeholder="userDialog.mode === 'create' ? '6-64 位密码' : '留空保持原密码'" /></div>
        <div class="form-hint">管理员可以查看并增删改所有用户、群组、二维码和会话；普通用户只能管理自己有权访问的群组与二维码。</div>
      </form>
      <template #footer><div class="dialog-footer"><button class="btn btn-ghost" type="button" @click="userDialog.visible = false">取消</button><button class="btn btn-signal" type="button" :disabled="userSaving" @click="submitUser">{{ userSaving ? '保存中…' : (userDialog.mode === 'create' ? '创建用户' : '保存修改') }}</button></div></template>
    </el-dialog>

    <!-- 群组新建/编辑 -->
    <el-dialog v-model="groupDialog.visible" :title="groupDialog.mode === 'create' ? '新建群组' : '编辑群组'" width="520px" class="app-dialog" append-to-body :close-on-click-modal="false" @closed="groupError = ''">
      <form class="dialog-form" @submit.prevent="submitGroup">
        <div v-if="groupError" class="form-error" role="alert">{{ groupError }}</div>
        <div class="form-field"><label for="admin-g-name">群组名称 <small>{{ groupForm.name.length }} / 40</small></label><input id="admin-g-name" v-model="groupForm.name" class="input" maxlength="40" placeholder="群组名称" /></div>
        <div class="form-field"><label for="admin-g-desc">群组简介 <small>{{ groupForm.description.length }} / 200</small></label><textarea id="admin-g-desc" v-model="groupForm.description" class="input" rows="3" maxlength="200" placeholder="选填"></textarea></div>
        <div class="form-field"><label for="admin-g-owner">群主</label>
          <select id="admin-g-owner" v-model="groupForm.ownerId" class="input"><option value="">请选择群主…</option><option v-for="u in users" :key="u.id" :value="u.id">{{ u.displayName || u.username }}（@{{ u.username }} · ID {{ u.id }}）</option></select>
        </div>
        <div class="form-hint">新建群组会自动生成一张系统邀请二维码，并把所选用户设为群主成员；修改群主时旧群主会降为普通成员。</div>
      </form>
      <template #footer><div class="dialog-footer"><button class="btn btn-ghost" type="button" @click="groupDialog.visible = false">取消</button><button class="btn btn-signal" type="button" :disabled="groupSaving" @click="submitGroup">{{ groupSaving ? '保存中…' : (groupDialog.mode === 'create' ? '创建群组' : '保存修改') }}</button></div></template>
    </el-dialog>

    <!-- 群组详情 -->
    <el-dialog v-model="groupDetailVisible" title="群组详情" width="640px" class="app-dialog" append-to-body>
      <div v-if="groupDetail" class="admin-detail">
        <div class="admin-detail-head"><b>{{ groupDetail.name }}</b><span class="role-pill">ID {{ groupDetail.id }}</span></div>
        <p class="admin-sub">{{ groupDetail.description || '暂无简介' }}</p>
        <div class="admin-kv"><span>邀请码</span><b class="mono">{{ groupDetail.inviteCode }}</b><span>群主</span><b>{{ groupDetail.ownerName }}（@{{ groupDetail.ownerUsername }}）</b><span>成员 / 二维码 / 扫码</span><b>{{ groupDetail.memberCount }} / {{ groupDetail.qrCount }} / {{ groupDetail.scanTotal }}</b></div>
        <div class="table-wrap"><table class="member-table"><thead><tr><th>成员</th><th>角色</th><th>加入时间</th></tr></thead><tbody>
          <tr v-for="m in groupDetail.members" :key="m.userId"><td><b>{{ m.displayName || m.username }}</b> <span class="admin-sub">@{{ m.username }} · ID {{ m.userId }}</span></td><td><span class="role-pill" :class="{ owner: m.role === 'OWNER' }">{{ m.role === 'OWNER' ? '群主' : '成员' }}</span></td><td class="mono">{{ fmtDate(m.joinedAt) }}</td></tr>
        </tbody></table></div>
      </div>
      <template #footer><div class="dialog-footer"><button class="btn btn-ghost" type="button" @click="groupDetailVisible = false">关闭</button></div></template>
    </el-dialog>

    <!-- 二维码新建/编辑 -->
    <el-dialog v-model="qrDialog.visible" :title="qrForm.mode === 'create' ? '新建二维码' : '编辑二维码'" width="560px" class="app-dialog" append-to-body :close-on-click-modal="false" @closed="qrError = ''">
      <form class="dialog-form" @submit.prevent="submitQr">
        <div v-if="qrError" class="form-error" role="alert">{{ qrError }}</div>
        <div v-if="qrForm.mode === 'create'" class="form-row-2">
          <div class="form-field"><label for="admin-q-group">所属群组</label><select id="admin-q-group" v-model="qrForm.groupId" class="input"><option value="">请选择群组…</option><option v-for="g in groups" :key="g.id" :value="g.id">{{ g.name }}（ID {{ g.id }}）</option></select></div>
          <div class="form-field"><label for="admin-q-type">类型</label><select id="admin-q-type" v-model="qrForm.type" class="input" @change="onQrTypeChange"><option value="LINK">链接</option><option value="TEXT">文本</option><option value="IMAGE">图片</option></select></div>
        </div>
        <div v-else class="form-hint">二维码 #{{ qrForm.id }} · 类型：{{ typeMeta(qrForm.type).label }} · 所属群组：{{ qrForm.groupName }}（类型和群组不可修改）</div>
        <div class="form-field"><label for="admin-q-title">标题 <small>{{ qrForm.title.length }} / 60</small></label><input id="admin-q-title" v-model="qrForm.title" class="input" maxlength="60" placeholder="例如：课程主页" /></div>
        <div class="form-field"><label for="admin-q-desc">描述 <small>选填，最多 200 字</small></label><textarea id="admin-q-desc" v-model="qrForm.description" class="input" rows="2" maxlength="200" placeholder="展示在二维码详情和公开分享页的简介"></textarea></div>
        <div v-if="qrForm.type === 'IMAGE'">
          <div class="form-field"><label>图片</label>
            <div class="admin-upload"><input type="file" accept="image/png,image/jpeg,image/gif,image/webp" :disabled="uploading" @change="onQrFile" /><span v-if="uploading" class="admin-sub"><SvgIcon name="refresh" class="spin" /> 正在上传…</span></div>
            <img v-if="qrForm.content" :src="qrForm.content" alt="图片预览" class="qr-preview" />
          </div>
        </div>
        <div v-else-if="qrForm.type === 'INVITE'" class="form-hint">群组邀请二维码由系统自动生成：仅可修改标题与描述，内容不可修改，也不能停用、改有效期或删除。</div>
        <div v-else class="form-field"><label for="admin-q-content">{{ qrForm.type === 'LINK' ? '目标链接' : '文本内容' }}</label>
          <textarea v-if="qrForm.type === 'TEXT'" id="admin-q-content" v-model="qrForm.content" class="input" rows="4" maxlength="5000" placeholder="输入文本内容"></textarea>
          <input v-else id="admin-q-content" v-model="qrForm.content" class="input" type="url" maxlength="5000" placeholder="https://example.com/" />
        </div>
        <template v-if="qrForm.type !== 'INVITE'">
          <div v-if="qrForm.mode === 'edit'" class="form-field"><label for="admin-q-status">状态</label><select id="admin-q-status" v-model="qrForm.status" class="input"><option value="ACTIVE">启用</option><option value="DISABLED">停用</option></select></div>
          <div class="form-field"><label class="admin-check"><input v-model="qrForm.neverExpires" type="checkbox" /> 永久有效</label>
            <input v-if="!qrForm.neverExpires" id="admin-q-expiry" v-model="qrForm.expiresAt" class="input" type="datetime-local" />
            <span v-if="!qrForm.neverExpires" class="form-hint">到期时间之后公开分享页将提示二维码已过期。</span>
          </div>
        </template>
        <div class="form-hint">{{ qrForm.mode === 'create' ? '由管理员新建的二维码，创建者记为所属群组的群主。' : '修改立即生效；删除会同时清理关联扫码记录，图片二维码还会清理上传的图片对象。' }}</div>
      </form>
      <template #footer><div class="dialog-footer"><button class="btn btn-ghost" type="button" @click="qrDialog.visible = false">取消</button><button class="btn btn-signal" type="button" :disabled="qrSaving || uploading" @click="submitQr">{{ qrSaving ? '保存中…' : (qrForm.mode === 'create' ? '创建二维码' : '保存修改') }}</button></div></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import SvgIcon from '../components/SvgIcon.vue'
import { adminApi, qrApi, typeMeta } from '../api'
import { useAuthStore } from '../stores/auth'
import { initialOf } from '../utils/format'

const auth = useAuthStore()
const loading = ref(false)
const loaded = ref(false)
const loadError = ref('')
const keyword = ref('')
const activeTab = ref('users')
const page = ref(1)
const overview = ref(null)
const users = ref([])
const groups = ref([])
const qrcodes = ref([])
const scans = ref([])
const sessions = ref([])

const tabs = computed(() => [
  { key: 'users', label: '用户', count: users.value.length },
  { key: 'groups', label: '群组', count: groups.value.length },
  { key: 'qrcodes', label: '二维码', count: qrcodes.value.length },
  { key: 'scans', label: '扫码记录', count: scans.value.length },
  { key: 'sessions', label: '登录会话', count: sessions.value.length }
])
const searchPlaceholder = computed(() => ({
  users: '按用户名、昵称、邮箱或角色筛选', groups: '按群组名、邀请码或群主筛选', qrcodes: '按标题、内容、群组或创建者筛选', scans: '按二维码、群组、IP 或 User-Agent 筛选', sessions: '按用户名、昵称或状态筛选'
}[activeTab.value] || '筛选当前列表'))
const canCreate = computed(() => ['users', 'groups', 'qrcodes'].includes(activeTab.value))
const createLabel = computed(() => ({ users: '新建用户', groups: '新建群组', qrcodes: '新建二维码' }[activeTab.value] || '新建'))

function fmtDate(v) {
  if (!v) return '—'
  const d = new Date(v)
  if (Number.isNaN(d.getTime())) return String(v)
  return d.toLocaleString('zh-CN', { hour12: false, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' })
}
function formatBytes(n) {
  if (n == null) return '—'
  if (n < 1024) return n + ' B'
  if (n < 1024 * 1024) return (n / 1024).toFixed(1) + ' KB'
  if (n < 1024 * 1024 * 1024) return (n / 1024 / 1024).toFixed(1) + ' MB'
  return (n / 1024 / 1024 / 1024).toFixed(2) + ' GB'
}
const hits = (v) => !keyword.value.trim() || String(v ?? '').toLowerCase().includes(keyword.value.trim().toLowerCase())
const filteredUsers = computed(() => users.value.filter(u => hits(u.username) || hits(u.displayName) || hits(u.email) || hits(u.role)))
const filteredGroups = computed(() => groups.value.filter(g => hits(g.name) || hits(g.inviteCode) || hits(g.ownerUsername) || hits(g.ownerName) || hits(g.description)))
const filteredQr = computed(() => qrcodes.value.filter(q => hits(q.title) || hits(q.description) || hits(q.content) || hits(q.groupName) || hits(q.creatorName) || hits(q.type)))
const filteredScans = computed(() => scans.value.filter(s => hits(s.qrTitle) || hits(s.groupName) || hits(s.ipAddress) || hits(s.userAgent) || String(s.qrCodeId) === keyword.value.trim()))
const filteredSessions = computed(() => sessions.value.filter(s => hits(s.username) || hits(s.displayName) || hits(s.active ? '有效 active' : '已过期 expired')))
const currentList = computed(() => ({ users: filteredUsers.value, groups: filteredGroups.value, qrcodes: filteredQr.value, scans: filteredScans.value, sessions: filteredSessions.value }[activeTab.value] || []))
const pageSize = computed(() => ({ users: 10, groups: 8, qrcodes: 8, scans: 12, sessions: 10 }[activeTab.value] || 10))
const pageCount = computed(() => Math.max(1, Math.ceil(currentList.value.length / pageSize.value)))
const pagedList = computed(() => currentList.value.slice((page.value - 1) * pageSize.value, page.value * pageSize.value))
const rangeStart = computed(() => (currentList.value.length ? (page.value - 1) * pageSize.value + 1 : 0))
const rangeEnd = computed(() => Math.min(page.value * pageSize.value, currentList.value.length))
watch([activeTab, keyword], () => { page.value = 1 })
watch(pageCount, (n) => { if (page.value > n) page.value = n })

async function loadAll() {
  loading.value = true; loadError.value = ''
  try {
    const [ov, us, gs, qs, ss, se] = await Promise.all([adminApi.overview(), adminApi.users(), adminApi.groups(), adminApi.qrcodes(), adminApi.scans(), adminApi.sessions()])
    overview.value = ov; users.value = us; groups.value = gs; qrcodes.value = qs; scans.value = ss; sessions.value = se; loaded.value = true
  } catch (e) { if (e.status !== 401) { loadError.value = e.message || '无法加载管理后台数据'; ElMessage.error(loadError.value) } }
  finally { loading.value = false }
}
onMounted(loadAll)

// ---------------------------------------------------------------- users
const userDialog = reactive({ visible: false, mode: 'create' })
const userForm = reactive({ id: null, username: '', displayName: '', email: '', role: 'USER', password: '' })
const userError = ref(''); const userSaving = ref(false)
function openCreateUser() { Object.assign(userForm, { id: null, username: '', displayName: '', email: '', role: 'USER', password: '' }); userError.value = ''; userDialog.mode = 'create'; userDialog.visible = true }
function openEditUser(u) { Object.assign(userForm, { id: u.id, username: u.username, displayName: u.displayName || '', email: u.email || '', role: u.role, password: '' }); userError.value = ''; userDialog.mode = 'edit'; userDialog.visible = true }
async function submitUser() {
  userError.value = ''; userSaving.value = true
  try {
    if (userDialog.mode === 'create') {
      if (!/^[a-zA-Z0-9_]{3,20}$/.test(userForm.username.trim())) throw new Error('用户名为 3-20 位字母、数字或下划线')
      if (!userForm.password || userForm.password.length < 6) throw new Error('密码至少 6 位')
      if (!userForm.displayName.trim()) throw new Error('请填写昵称')
      await adminApi.createUser({ username: userForm.username.trim(), password: userForm.password, displayName: userForm.displayName.trim(), email: userForm.email.trim() || null, role: userForm.role })
      ElMessage.success('用户已创建')
    } else {
      if (!userForm.displayName.trim()) throw new Error('请填写昵称')
      if (userForm.password && userForm.password.length < 6) throw new Error('密码至少 6 位')
      const payload = { displayName: userForm.displayName.trim(), email: userForm.email.trim() || null, role: userForm.role }
      if (userForm.password) payload.password = userForm.password
      await adminApi.updateUser(userForm.id, payload)
      ElMessage.success('用户已更新')
      if (userForm.id === auth.user?.id) await auth.fetchMe()
    }
    userDialog.visible = false; await loadAll()
  } catch (e) { userError.value = e.message || '保存失败' } finally { userSaving.value = false }
}
async function removeUser(u) {
  try {
    await ElMessageBox.confirm(`删除用户「${u.displayName || u.username}」会同时删除其拥有的群组、创建的二维码、相关扫码记录、成员关系和上传图片，且不可恢复。确定删除吗？`, '删除用户', { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' })
    await adminApi.removeUser(u.id); ElMessage.success('用户已删除'); await loadAll()
  } catch (e) { if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || '删除用户失败') }
}

// ---------------------------------------------------------------- groups
const groupDialog = reactive({ visible: false, mode: 'create' })
const groupForm = reactive({ id: null, name: '', description: '', ownerId: '' })
const groupError = ref(''); const groupSaving = ref(false)
const groupDetailVisible = ref(false); const groupDetail = ref(null)
function openCreateGroup() { Object.assign(groupForm, { id: null, name: '', description: '', ownerId: auth.user?.id || '' }); groupError.value = ''; groupDialog.mode = 'create'; groupDialog.visible = true }
function openEditGroup(g) { Object.assign(groupForm, { id: g.id, name: g.name, description: g.description || '', ownerId: g.ownerId }); groupError.value = ''; groupDialog.mode = 'edit'; groupDialog.visible = true }
async function openGroupDetail(g) {
  try { groupDetail.value = await adminApi.group(g.id); groupDetailVisible.value = true }
  catch (e) { ElMessage.error(e.message || '群组详情加载失败') }
}
async function submitGroup() {
  groupError.value = ''; groupSaving.value = true
  try {
    if (groupForm.name.trim().length < 2) throw new Error('群组名称至少 2 个字符')
    if (!groupForm.ownerId) throw new Error('请选择群主')
    if (groupDialog.mode === 'create') {
      await adminApi.createGroup({ name: groupForm.name.trim(), description: groupForm.description.trim(), ownerId: Number(groupForm.ownerId) })
      ElMessage.success('群组已创建，邀请二维码已自动生成')
    } else {
      await adminApi.updateGroup(groupForm.id, { name: groupForm.name.trim(), description: groupForm.description.trim(), ownerId: Number(groupForm.ownerId) })
      ElMessage.success('群组已更新')
    }
    groupDialog.visible = false; await loadAll()
  } catch (e) { groupError.value = e.message || '保存群组失败' } finally { groupSaving.value = false }
}
async function removeGroup(g) {
  try {
    await ElMessageBox.confirm(`删除群组「${g.name}」会同时删除群内全部二维码、成员关系、扫码记录和上传图片，且不可恢复。确定删除吗？`, '删除群组', { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' })
    await adminApi.removeGroup(g.id); ElMessage.success('群组已删除'); await loadAll()
  } catch (e) { if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || '删除群组失败') }
}

// ---------------------------------------------------------------- QR codes
const qrDialog = reactive({ visible: false })
const qrForm = reactive({ mode: 'create', id: null, groupId: '', groupName: '', type: 'LINK', title: '', description: '', content: '', status: 'ACTIVE', neverExpires: true, expiresAt: '' })
const qrError = ref(''); const qrSaving = ref(false); const uploading = ref(false)
const pad = (n) => String(n).padStart(2, '0')
function toLocalInput(iso) { if (!iso) return ''; const d = new Date(iso); if (Number.isNaN(d.getTime())) return ''; return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}` }
function openCreateQr() { Object.assign(qrForm, { mode: 'create', id: null, groupId: groups.value[0]?.id || '', groupName: '', type: 'LINK', title: '', description: '', content: '', status: 'ACTIVE', neverExpires: true, expiresAt: '' }); qrError.value = ''; qrDialog.visible = true }
function openEditQr(q) { Object.assign(qrForm, { mode: 'edit', id: q.id, groupId: q.groupId, groupName: q.groupName, type: q.type, title: q.title || '', description: q.description || '', content: q.content || '', status: q.status || 'ACTIVE', neverExpires: !q.expiresAt, expiresAt: toLocalInput(q.expiresAt) }); qrError.value = ''; qrDialog.visible = true }
function onQrTypeChange() { qrForm.content = '' }
async function onQrFile(e) {
  const file = e.target.files?.[0]; if (!file) return
  if (file.size > 5 * 1024 * 1024) { ElMessage.error('图片不能超过 5MB'); e.target.value = ''; return }
  uploading.value = true; qrError.value = ''
  try { const res = await qrApi.uploadImage(file); qrForm.content = res.url; ElMessage.success('图片已上传') }
  catch (err) { qrError.value = err.message || '图片上传失败' } finally { uploading.value = false; e.target.value = '' }
}
async function submitQr() {
  qrError.value = ''; qrSaving.value = true
  try {
    if (!qrForm.title.trim()) throw new Error('标题不能为空')
    if (qrForm.mode === 'create') {
      if (!qrForm.groupId) throw new Error('请选择所属群组')
      if (qrForm.type === 'IMAGE' && !qrForm.content) throw new Error('请先上传图片')
      if (qrForm.type === 'LINK' && !/^https?:\/\/\S+$/i.test(qrForm.content.trim())) throw new Error('链接必须以 http:// 或 https:// 开头')
      if (qrForm.type === 'TEXT' && !qrForm.content.trim()) throw new Error('文本内容不能为空')
      let expiresAt = null
      if (!qrForm.neverExpires) { if (!qrForm.expiresAt) throw new Error('请选择到期时间，或勾选永久有效'); expiresAt = new Date(qrForm.expiresAt).toISOString() }
      await adminApi.createQrcode({ groupId: Number(qrForm.groupId), type: qrForm.type, title: qrForm.title.trim(), description: qrForm.description.trim() || null, content: qrForm.content.trim(), expiresAt })
      ElMessage.success('二维码已创建')
    } else {
      const payload = { title: qrForm.title.trim(), description: qrForm.description.trim() }
      if (qrForm.type !== 'INVITE') {
        if (qrForm.type === 'IMAGE' && !qrForm.content) throw new Error('图片不能为空')
        if (qrForm.type === 'LINK' && !/^https?:\/\/\S+$/i.test(qrForm.content.trim())) throw new Error('链接必须以 http:// 或 https:// 开头')
        if (qrForm.type === 'TEXT' && !qrForm.content.trim()) throw new Error('文本内容不能为空')
        payload.content = qrForm.content.trim(); payload.status = qrForm.status
        if (qrForm.neverExpires) { payload.neverExpires = true; payload.expiresAt = null }
        else { if (!qrForm.expiresAt) throw new Error('请选择到期时间，或勾选永久有效'); payload.neverExpires = false; payload.expiresAt = new Date(qrForm.expiresAt).toISOString() }
      }
      await adminApi.updateQrcode(qrForm.id, payload); ElMessage.success('二维码已更新')
    }
    qrDialog.visible = false; await loadAll()
  } catch (e) { qrError.value = e.message || '保存二维码失败' } finally { qrSaving.value = false }
}
async function removeQr(q) {
  try {
    await ElMessageBox.confirm(`删除二维码「${q.title}」会同时删除其扫码记录；图片二维码还会清理上传的图片对象，且不可恢复。确定删除吗？`, '删除二维码', { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' })
    await adminApi.removeQrcode(q.id); ElMessage.success('二维码已删除'); await loadAll()
  } catch (e) { if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || '删除二维码失败') }
}

// ------------------------------------------------------------ sessions
async function revokeSession(s) {
  try {
    await ElMessageBox.confirm(`将强制下线「${s.displayName || s.username}」的这条登录会话（ID ${s.id}），对方需要重新登录。确定继续吗？`, '下线会话', { type: 'warning', confirmButtonText: '确认下线', cancelButtonText: '取消' })
    await adminApi.revokeSession(s.id); ElMessage.success('会话已下线'); await loadAll()
  } catch (e) { if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || '下线会话失败') }
}

function openCreate() { if (activeTab.value === 'users') openCreateUser(); else if (activeTab.value === 'groups') openCreateGroup(); else if (activeTab.value === 'qrcodes') openCreateQr() }
</script>

<style scoped>
.admin-lead{margin:var(--sp-3) 0 0;color:var(--ink-3);font-size:12.5px;line-height:1.7}
.admin-overview{display:grid;grid-template-columns:repeat(6,minmax(0,1fr));gap:var(--sp-3);margin-top:var(--sp-4)}
.ov-card{border:1px solid var(--line);background:var(--surface);padding:var(--sp-3) var(--sp-4);min-width:0;position:relative}
.ov-card::before{content:"";position:absolute;left:0;top:0;width:3px;height:100%;background:var(--signal)}
.ov-k{display:block;font-size:11px;letter-spacing:.06em;color:var(--ink-3);font-family:var(--f-tech)}
.ov-n{display:block;font-family:var(--f-tech);font-size:27px;line-height:1.15;margin:5px 0 3px;color:var(--ink);font-weight:500;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.ov-n-sm{font-size:19px;line-height:34px}
.ov-n i{font-size:14px;font-style:normal;color:var(--ink-3);margin-left:2px}
.ov-card small{display:block;font-size:11px;color:var(--ink-3);line-height:1.5;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.admin-panel{margin-top:var(--sp-4);overflow:hidden}
.admin-bar{display:flex;align-items:center;justify-content:space-between;gap:var(--sp-3);padding:0 var(--sp-4);border-bottom:1px solid var(--line);flex-wrap:wrap}
.admin-tabs{flex:1;min-width:320px}
.admin-actions{display:flex;align-items:center;gap:var(--sp-2);padding:var(--sp-2) 0;flex-wrap:wrap}
.admin-search{display:flex;align-items:center;gap:6px;border:1px solid var(--line-strong);background:var(--input-bg);height:34px;padding:0 var(--sp-2);min-width:210px;transition:border-color var(--dur-fast),box-shadow var(--dur-fast)}
.admin-search:focus-within{border-color:var(--focus);box-shadow:0 0 0 2px color-mix(in srgb,var(--focus) 18%,transparent)}
.admin-search input{border:none;outline:none;background:transparent;color:var(--ink);font-size:13px;width:100%;font-family:var(--f-sans)}
.admin-search .ico{width:13px;height:13px;color:var(--ink-3);flex:0 0 auto}
.admin-table{min-width:880px}
.admin-qr-table{min-width:1040px}
.admin-table td{padding:var(--sp-3);font-size:12.5px;vertical-align:middle}
.admin-table th{padding:var(--sp-3)}
.admin-title{display:block;font-weight:700;color:var(--ink);font-size:13px;max-width:250px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.admin-sub{display:block;color:var(--ink-3);font-size:12px;line-height:1.5;margin-top:2px;max-width:290px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.admin-clip{max-width:230px}
.admin-nowrap{white-space:nowrap;font-size:12px!important}
.admin-me{font-family:var(--f-sans);font-size:10px;font-style:normal;color:var(--ink-3);font-weight:400;margin-left:6px;border:1px solid var(--line-strong);padding:1px 4px;vertical-align:1px}
.admin-self{font-size:11px;color:var(--ink-4);white-space:nowrap;padding:5px 2px}
.admin-table .table-actions{flex-wrap:wrap;min-width:150px}
.admin-table .table-actions button,.admin-link{color:var(--ink-3);font-size:12px;display:inline-flex;align-items:center;gap:4px;white-space:nowrap;text-decoration:none;padding:5px 6px;transition:color var(--dur-fast)}
.admin-table .table-actions button:hover,.admin-link:hover{color:var(--ink)}
.admin-table .table-actions button.danger:hover{color:#d0473a}
.admin-type.type-invite{background:var(--signal);border-color:var(--signal);color:var(--on-signal)}
.admin-type.type-link{border-color:var(--accent-link);color:var(--accent-link)}
.admin-type.type-text{border-color:var(--accent-text);color:var(--accent-text)}
.admin-type.type-image{border-color:var(--accent-image);color:var(--accent-image)}
.admin-empty{text-align:center!important;color:var(--ink-3)!important;padding:30px 12px!important;font-size:12px!important}
.admin-ua{max-width:250px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;font-size:12px!important;color:var(--ink-3)!important}
.admin-pager{display:flex;align-items:center;justify-content:space-between;gap:var(--sp-3);padding:var(--sp-3) var(--sp-4);border-top:1px solid var(--line-soft);flex-wrap:wrap}
.admin-pages{display:flex;align-items:center;gap:8px}
.admin-loading{display:flex;align-items:center;justify-content:center;gap:8px;padding:42px 12px;color:var(--ink-3);font-size:12px}
.admin-error{padding:28px 12px;margin:0}
.admin-detail-head{display:flex;align-items:center;justify-content:space-between;gap:10px}
.admin-detail-head b{font-size:18px}
.admin-detail .admin-sub{max-width:none;white-space:normal;margin:5px 0 10px}
.admin-kv{display:grid;grid-template-columns:120px 1fr;gap:6px var(--sp-3);font-size:12px;border:1px solid var(--line);padding:var(--sp-3);background:var(--surface-2);margin-bottom:var(--sp-3)}
.admin-kv span{color:var(--ink-3)}
.admin-kv b{font-weight:600;color:var(--ink);word-break:break-all}
.form-row-2{display:grid;grid-template-columns:1fr 1fr;gap:var(--sp-3)}
.admin-upload{display:flex;align-items:center;gap:var(--sp-2);flex-wrap:wrap}
.admin-upload input[type=file]{font-size:12px;color:var(--ink-2);max-width:100%}
.qr-preview{display:block;margin-top:var(--sp-2);max-width:220px;max-height:160px;object-fit:contain;border:1px solid var(--plate-edge);background:var(--plate-bg);padding:6px;border-radius:0}
.admin-check{display:flex!important;align-items:center;gap:6px;font-weight:500!important;cursor:pointer}
.admin-check input{accent-color:var(--signal)}
@media (max-width:1200px){.admin-overview{grid-template-columns:repeat(3,minmax(0,1fr))}}
@media (max-width:720px){.admin-overview{grid-template-columns:repeat(2,minmax(0,1fr))}.admin-bar{padding:6px 10px}.admin-tabs{min-width:0;flex-wrap:wrap;height:auto;gap:2px}.admin-actions{width:100%;padding-top:2px}.admin-search{flex:1;min-width:150px}.form-row-2{grid-template-columns:1fr}.admin-pager{padding:9px 10px}.admin-kv{grid-template-columns:100px 1fr}}
</style>
