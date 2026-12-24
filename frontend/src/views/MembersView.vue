<template>
  <div class="page-body">
    <section class="hero">
      <span class="hero-ghost" aria-hidden="true">MEMBERS</span>
      <h1><span class="br">[</span>成员管理<span class="br">]</span></h1>
    </section>
    <div class="reg-strip" aria-hidden="true"><i class="m"></i><i class="c"></i><i class="y"></i><i class="line"></i></div>
    <div v-if="!groupStore.groups.length && !groupStore.loading" class="empty-state">
      <div class="empty-mark"><SvgIcon name="user" /></div>
      <h3>还没有群组</h3>
      <p>创建或加入一个群组后，就可以在这里查看成员名单并管理成员。</p>
      <button class="btn btn-signal" type="button" @click="router.push({ name: 'groups', query: { create: '1' } })"><SvgIcon name="plus" />创建群组</button>
    </div>
    <template v-else>
      <div class="toolbar">
        <div class="toolbar-left">
          <label class="select-inline" for="members-group">当前群组
            <select id="members-group" :value="groupStore.currentGroupId" @change="onSelectGroup">
              <option v-for="g in groupStore.groups" :key="g.id" :value="g.id">{{ g.name }}</option>
            </select>
          </label>
        </div>
        <div class="toolbar-right">
          <button class="btn btn-ghost btn-sm" type="button" @click="loadDetail"><SvgIcon name="refresh" />刷新名单</button>
          <button class="btn btn-ghost btn-sm" type="button" @click="router.push('/groups')">查看全部群组</button>
        </div>
      </div>
      <div class="page-grid">
        <section class="panel panel-flush">
          <div class="panel-head">
            <div><div class="panel-title">群组成员</div><div class="panel-sub" style="margin-top:5px;padding-left:11px">共 {{ detail?.memberCount ?? '—' }} 位成员，我的身份：{{ detail?.role === 'OWNER' ? '群主' : '成员' }}</div></div>
            <span class="pg-info" v-if="detail">邀请码 <b>{{ detail.inviteCode }}</b></span>
          </div>
          <div v-if="loading" class="empty-state" style="border:none;margin:0;background:none"><span class="pg-info">正在加载成员名单…</span></div>
          <div v-else-if="error" class="empty-state" style="border:none;margin:0;background:none">
            <p>{{ error }}</p><button class="btn btn-ghost btn-sm" type="button" @click="loadDetail">重试</button>
          </div>
          <div v-else-if="detail" class="table-wrap">
            <table class="member-table">
              <thead><tr><th>成员</th><th>角色</th><th>加入时间</th><th style="text-align:right">操作</th></tr></thead>
              <tbody>
                <tr v-for="m in detail.members" :key="m.userId">
                  <td><div class="member-cell"><span class="member-ava">{{ initialOf(m.displayName || m.username) }}</span><div><b>{{ m.displayName || m.username }}<span v-if="m.userId === auth.user?.id" style="display:inline-block;font-family:var(--f-sans);font-size:10px;color:var(--ink-3);font-weight:400;margin-left:6px">（我）</span></b><span>@{{ m.username }}</span></div></div></td>
                  <td><span class="role-pill" :class="{ owner: m.role === 'OWNER' }">{{ m.role === 'OWNER' ? '群主' : '成员' }}</span></td>
                  <td class="mono" style="font-size:11px">{{ formatDate(m.joinedAt) }}</td>
                  <td>
                    <div class="table-actions">
                      <button v-if="detail.role === 'OWNER' && m.role !== 'OWNER'" class="danger" type="button" :disabled="removingId === m.userId" @click="removeMember(m)"><SvgIcon name="trash" />{{ removingId === m.userId ? '处理中…' : '移出群组' }}</button>
                      <span v-else style="font-size:11px;color:var(--ink-4)">—</span>
                    </div>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </section>
        <aside class="invite-card">
          <div class="panel-title">邀请新成员</div>
          <template v-if="detail">
            <div>
              <div class="pg-info" style="margin-bottom:6px">群组邀请码</div>
              <div class="invite-code-big">{{ detail.inviteCode }}</div>
            </div>
            <div class="invite-desc">把邀请码或加入链接发给想邀请的人。对方登录后，在「扫码加入」页面输入邀请码即可加入群组；也可以直接分享群组里的「新成员邀请」二维码让对方扫码。</div>
            <div style="display:flex;gap:8px;flex-wrap:wrap">
              <button class="btn btn-dark btn-sm" type="button" @click="copyInviteCode"><SvgIcon name="copy" />复制邀请码</button>
              <button class="btn btn-ghost btn-sm" type="button" @click="copyInviteLink"><SvgIcon name="link" />复制加入链接</button>
            </div>
            <div class="divider"></div>
            <div class="cgb-meta" style="color:var(--ink-3)"><span><b style="color:var(--ink)">{{ detail.memberCount }}</b>位成员</span><span><b style="color:var(--ink)">{{ detail.qrCount }}</b>个二维码</span></div>
            <button class="btn btn-ghost btn-sm" type="button" @click="router.push('/qrcodes')"><SvgIcon name="qr" />查看群组二维码</button>
          </template>
          <span v-else class="pg-info">加载群组信息后显示邀请方式。</span>
        </aside>
      </div>
    </template>
  </div>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import SvgIcon from '../components/SvgIcon.vue'
import { groupApi } from '../api'
import { useAuthStore } from '../stores/auth'
import { useGroupStore } from '../stores/group'
import { copyText, formatDate, initialOf } from '../utils/format'

const router = useRouter()
const auth = useAuthStore()
const groupStore = useGroupStore()
const detail = ref(null)
const loading = ref(false)
const error = ref('')
const removingId = ref(null)

async function loadDetail() {
  const gid = groupStore.currentGroupId
  if (!gid) { detail.value = null; return }
  loading.value = true; error.value = ''
  try { detail.value = await groupApi.detail(gid) }
  catch (e) { error.value = e.message || '成员名单加载失败'; detail.value = null }
  finally { loading.value = false }
}

function onSelectGroup(e) { groupStore.setCurrentGroup(Number(e.target.value)) }
watch(() => groupStore.currentGroupId, () => { loadDetail() })

async function removeMember(m) {
  if (!detail.value) return
  try {
    await ElMessageBox.confirm(`确定将「${m.displayName || m.username}」移出群组「${detail.value.name}」吗？移出后，对方将无法再查看这个群组的二维码。`, '移除成员', { type: 'warning', confirmButtonText: '确认移除', cancelButtonText: '取消' })
  } catch (e) { return }
  removingId.value = m.userId
  try {
    await groupApi.removeMember(detail.value.id, m.userId)
    ElMessage.success('成员已移出群组')
    await Promise.all([loadDetail(), groupStore.refresh()])
  } catch (e) { ElMessage.error(e.message || '移除失败，请稍后再试') }
  finally { removingId.value = null }
}

async function copyInviteCode() { const ok = await copyText(detail.value?.inviteCode || ''); ok ? ElMessage.success('邀请码已复制') : ElMessage.error('复制失败，请手动选择复制') }
async function copyInviteLink() { const link = `${window.location.origin}/join?code=${detail.value?.inviteCode || ''}`; const ok = await copyText(link); ok ? ElMessage.success('加入链接已复制') : ElMessage.error('复制失败，请手动复制') }

onMounted(async () => {
  try { await groupStore.refresh() } catch (e) { if (e.status !== 401) ElMessage.error(e.message || '群组加载失败') }
  await loadDetail()
})
</script>
